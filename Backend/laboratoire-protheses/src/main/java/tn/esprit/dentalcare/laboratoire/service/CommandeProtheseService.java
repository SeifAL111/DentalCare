package tn.esprit.dentalcare.laboratoire.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.domain.Laboratoire;
import tn.esprit.dentalcare.laboratoire.domain.Retouche;
import tn.esprit.dentalcare.laboratoire.domain.StatutProthese;
import tn.esprit.dentalcare.laboratoire.dto.LaboratoireRequest;
import tn.esprit.dentalcare.laboratoire.exception.ConflitException;
import tn.esprit.dentalcare.laboratoire.exception.IntrouvableException;
import tn.esprit.dentalcare.laboratoire.messaging.LaboEvent;
import tn.esprit.dentalcare.laboratoire.messaging.PlanEvent;
import tn.esprit.dentalcare.laboratoire.repository.CommandeProtheseRepository;
import tn.esprit.dentalcare.laboratoire.repository.LaboratoireRepository;
import tn.esprit.dentalcare.laboratoire.repository.RetoucheRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CommandeProtheseService {

    private final CommandeProtheseRepository commandeRepository;
    private final LaboratoireRepository laboratoireRepository;
    private final RetoucheRepository retoucheRepository;
    private final ApplicationEventPublisher events;

    @Value("${labo.commandes.delai-jours:14}")
    private int delaiJours;

    /** Actes du plan qui demandent une prothèse au laboratoire. */
    private static final Set<String> ACTES_AVEC_PROTHESE = Set.of("POSE_COURONNE");

    // Machine à états : définit les transitions autorisées (EN_ATTENTE -> ACCEPTEE -> EN_FABRICATION -> CONTROLE -> PRETE -> LIVREE -> POSEE + RETOUCHE)
    private static final Map<StatutProthese, Set<StatutProthese>> TRANSITIONS_AUTORISEES = Map.of(
            StatutProthese.EN_ATTENTE, Set.of(StatutProthese.ACCEPTEE, StatutProthese.ANNULEE),
            StatutProthese.ACCEPTEE, Set.of(StatutProthese.EN_FABRICATION, StatutProthese.ANNULEE),
            StatutProthese.EN_FABRICATION, Set.of(StatutProthese.CONTROLE),
            StatutProthese.CONTROLE, Set.of(StatutProthese.PRETE, StatutProthese.RETOUCHE),
            StatutProthese.PRETE, Set.of(StatutProthese.LIVREE),
            StatutProthese.LIVREE, Set.of(StatutProthese.POSEE, StatutProthese.RETOUCHE),
            StatutProthese.POSEE, Set.of(StatutProthese.RETOUCHE),
            StatutProthese.RETOUCHE, Set.of(StatutProthese.EN_FABRICATION)
    );

    // 1. Créer, modifier ou supprimer un laboratoire
    @Transactional
    public Laboratoire creerLaboratoire(LaboratoireRequest request) {
        return laboratoireRepository.save(copier(request, new Laboratoire()));
    }

    @Transactional
    public Laboratoire modifierLaboratoire(Long id, LaboratoireRequest request) {
        return laboratoireRepository.save(copier(request, trouverLaboratoire(id)));
    }

    /** Un laboratoire qui a des commandes garde son historique : on le suspend, on ne le supprime pas. */
    @Transactional
    public void supprimerLaboratoire(Long id) {
        Laboratoire laboratoire = trouverLaboratoire(id);
        if (commandeRepository.existsByLaboratoireId(id)) {
            throw new ConflitException("Le laboratoire " + laboratoire.getNom()
                    + " a des commandes : il peut être suspendu, pas supprimé");
        }
        laboratoireRepository.delete(laboratoire);
    }

    private static Laboratoire copier(LaboratoireRequest request, Laboratoire laboratoire) {
        laboratoire.setNom(request.nom().trim());
        laboratoire.setAdresse(request.adresse());
        laboratoire.setTelephone(request.telephone());
        laboratoire.setEmail(request.email());
        return laboratoire;
    }

    // 2. Créer une nouvelle commande de prothèse
    @Transactional
    public CommandeProthese creerCommande(CommandeProthese commande, Long laboratoireId) {
        Laboratoire lab = laboratoireRepository.findById(laboratoireId)
                .orElseThrow(() -> new IntrouvableException("Laboratoire introuvable : " + laboratoireId));

        if (!lab.accepteDesCommandes()) {
            throw new ConflitException("Le laboratoire " + lab.getNom() + " est suspendu : il n'accepte pas de commande");
        }

        commande.setLaboratoire(lab);
        commande.setStatut(StatutProthese.EN_ATTENTE);
        commande.setDateDemande(LocalDate.now());

        return commandeRepository.save(commande);
    }

    // 3. Récupérer une commande par ID
    public CommandeProthese trouverParId(Long id) {
        return commandeRepository.findById(id)
                .orElseThrow(() -> new IntrouvableException("Commande introuvable : " + id));
    }

    // 4. Changer le statut avec garde de transition
    @Transactional
    public CommandeProthese changerStatut(Long id, StatutProthese nouveauStatut) {
        CommandeProthese commande = trouverParId(id);
        StatutProthese statutActuel = commande.getStatut();

        Set<StatutProthese> autorises = TRANSITIONS_AUTORISEES.getOrDefault(statutActuel, Set.of());
        if (!autorises.contains(nouveauStatut)) {
            throw new ConflitException(
                    "Transition interdite de " + statutActuel + " vers " + nouveauStatut
            );
        }

        commande.setStatut(nouveauStatut);
        CommandeProthese enregistree = commandeRepository.save(commande);
        if (nouveauStatut == StatutProthese.PRETE) {
            events.publishEvent(LaboEvent.prete(enregistree)); // envoyé à RabbitMQ après le commit
        }
        return enregistree;
    }

    // 5. Demander une retouche sur une commande
    @Transactional
    public Retouche ajouterRetouche(Long commandeId, String motif) {
        CommandeProthese commande = trouverParId(commandeId);

        // Même machine à états que changerStatut : on ne retouche pas une prothèse qui n'existe pas encore
        if (!TRANSITIONS_AUTORISEES.getOrDefault(commande.getStatut(), Set.of()).contains(StatutProthese.RETOUCHE)) {
            throw new ConflitException("Retouche impossible : la commande " + commandeId + " est " + commande.getStatut()
                    + " (il faut CONTROLE, LIVREE ou POSEE)");
        }

        Retouche retouche = Retouche.builder()
                .motif(motif)
                .dateDemandeRetouche(LocalDate.now())
                .commandeProthese(commande)
                .build();

        commande.setStatut(StatutProthese.RETOUCHE);
        commandeRepository.save(commande);

        return retoucheRepository.save(retouche);
    }

    public List<Retouche> listerRetouches(Long commandeId) {
        trouverParId(commandeId);
        return retoucheRepository.findByCommandeProtheseId(commandeId);
    }

    public List<Laboratoire> listerLaboratoires() {
        return laboratoireRepository.findAll(Sort.by("id"));
    }

    public Laboratoire trouverLaboratoire(Long id) {
        return laboratoireRepository.findById(id)
                .orElseThrow(() -> new IntrouvableException("Laboratoire introuvable : " + id));
    }

    // 6. Lister les commandes d'un laboratoire spécifique
    public List<CommandeProthese> listerParLaboratoire(Long laboratoireId) {
        trouverLaboratoire(laboratoireId);
        return commandeRepository.findByLaboratoireId(laboratoireId);
    }

    // 7. Détecter les commandes en retard (datePromesse dépassée et non livrée/posée)
    public List<CommandeProthese> listerCommandesEnRetard() {
        LocalDate aujourdhui = LocalDate.now();
        return commandeRepository.findAll().stream()
                .filter(c -> c.getDatePromesse() != null && c.getDatePromesse().isBefore(aujourdhui))
                .filter(c -> c.getStatut() != StatutProthese.LIVREE && c.getStatut() != StatutProthese.POSEE
                        && c.getStatut() != StatutProthese.ANNULEE)
                .toList();
    }

    public List<CommandeProthese> listerCommandes() {
        return commandeRepository.findAllByOrderByIdDesc();
    }

    // 8. Un laboratoire suspendu ne reçoit plus de commande ; celles en cours continuent
    @Transactional
    public Laboratoire suspendre(Long id) {
        Laboratoire laboratoire = trouverLaboratoire(id);
        laboratoire.setSuspendu(true);
        return laboratoireRepository.save(laboratoire);
    }

    @Transactional
    public Laboratoire reprendre(Long id) {
        Laboratoire laboratoire = trouverLaboratoire(id);
        laboratoire.setSuspendu(false);
        return laboratoireRepository.save(laboratoire);
    }

    /**
     * 9. Plan accepté : une commande par couronne, confiée au premier laboratoire qui accepte des commandes.
     * S'il n'y en a aucun, le refus est publié et plan-traitement annule l'acceptation (Saga).
     * Renvoie le nombre de commandes créées : 0 si le même message arrive deux fois.
     */
    @Transactional
    public int commanderPourPlan(PlanEvent plan) {
        List<PlanEvent.EtapePlanifiee> etapes = plan.etapesPlanifiees() == null ? List.of()
                : plan.etapesPlanifiees().stream()
                        .filter(e -> ACTES_AVEC_PROTHESE.contains(e.acteCode()))
                        .filter(e -> !commandeRepository.existsByEtapePlanIdAndStatutNot(e.etapeId(), StatutProthese.ANNULEE))
                        .toList();
        if (etapes.isEmpty()) {
            return 0;
        }
        Laboratoire laboratoire = laboratoireRepository.findAll(Sort.by("id")).stream()
                .filter(Laboratoire::accepteDesCommandes).findFirst().orElse(null);
        if (laboratoire == null) {
            events.publishEvent(LaboEvent.refusee(plan.planId(), plan.patientId(),
                    "Aucun laboratoire n'accepte de commande pour le moment"));
            return 0;
        }
        for (PlanEvent.EtapePlanifiee etape : etapes) {
            creerCommande(CommandeProthese.builder()
                    .patientId(plan.patientId())
                    .planId(plan.planId())
                    .etapePlanId(etape.etapeId())
                    .dent(etape.dent())
                    .typeProthese(etape.dent() == null ? "Couronne" : "Couronne dent " + etape.dent())
                    .datePromesse(LocalDate.now().plusDays(delaiJours))
                    .build(), laboratoire.getId());
        }
        return etapes.size();
    }

    // 10. Plan abandonné ou acceptation annulée : on annule ce qui n'est pas encore en fabrication
    @Transactional
    public int annulerPourPlan(Long planId) {
        List<CommandeProthese> annulables = commandeRepository.findByPlanId(planId).stream()
                .filter(c -> c.getStatut() == StatutProthese.EN_ATTENTE || c.getStatut() == StatutProthese.ACCEPTEE)
                .toList();
        annulables.forEach(c -> c.setStatut(StatutProthese.ANNULEE));
        return annulables.size();
    }
}
