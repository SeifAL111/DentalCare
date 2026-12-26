package tn.esprit.dentalcare.coordination.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.coordination.client.AgendaIndisponibleException;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.domain.EvenementTraite;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;
import tn.esprit.dentalcare.coordination.messaging.AgendaEvent;
import tn.esprit.dentalcare.coordination.messaging.LaboEvent;
import tn.esprit.dentalcare.coordination.messaging.SuiviEvent;
import tn.esprit.dentalcare.coordination.repository.EvenementTraiteRepository;

/**
 * Transforme chaque événement reçu en trace d'audit, puis en message ou en proposition. Ce sont des règles
 * fixes, et une proposition n'agit jamais seule : une personne doit l'approuver.
 */
@Service
@Transactional
public class EvenementService {

    private static final Logger log = LoggerFactory.getLogger(EvenementService.class);
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter JOUR_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private final EvenementTraiteRepository traites;
    private final PropositionService propositions;
    private final AssistantService assistant;
    private final AuditService audit;
    private final AgendaPort agenda;

    public EvenementService(EvenementTraiteRepository traites, PropositionService propositions,
                            AssistantService assistant, AuditService audit, AgendaPort agenda) {
        this.traites = traites;
        this.propositions = propositions;
        this.assistant = assistant;
        this.audit = audit;
        this.agenda = agenda;
    }

    public void traiter(LaboEvent event) {
        if (dejaTraite(event.type(), event.commandeId(), event.date())) {
            return;
        }
        if (LaboEvent.PROTHESE_PRETE.equals(event.type())) {
            tracer("PROTHESE_PRETE", event.typeProthese() + " de " + event.patientId() + " est prête");
            assistant.ecrire(event.patientId(), "Prothèse",
                    "Prothèse prête au laboratoire : " + event.typeProthese() + ". La pose peut être planifiée.");
        } else if (LaboEvent.PROTHESE_EN_RETARD.equals(event.type())) {
            tracer("PROTHESE_EN_RETARD", event.typeProthese() + " de " + event.patientId()
                    + ", promise le " + event.datePromesse().format(JOUR));
            proposerApresRetard(event);
        }
    }

    public void traiter(AgendaEvent event) {
        if (dejaTraite(event.type(), event.rendezVousId(), event.date())) {
            return;
        }
        String acte = event.acteCode().toLowerCase().replace('_', ' '); // POSE_COURONNE → pose couronne
        String creneau = acte + " le " + event.debut().format(JOUR_HEURE);
        tracer("CRENEAU_LIBERE", creneau + (event.patientOffre() == null
                ? ", aucun patient en attente" : ", offert à " + event.patientOffre()));
        if (event.patientOffre() != null) {
            propositions.proposer(proposition(TypeProposition.PREVENIR_PATIENT, event.patientOffre(),
                    "Un créneau s'est libéré : " + creneau + ". L'offre expire le "
                            + event.offreExpireLe().format(JOUR_HEURE) + ".").build());
        }
    }

    public void traiter(SuiviEvent event) {
        if (dejaTraite(event.type(), event.suiviId(), event.date())) {
            return;
        }
        String detail = "Suivi " + event.suiviId() + " de " + event.patientId() + " : " + event.motif();
        if (SuiviEvent.COMPLICATION_SUSPECTEE.equals(event.type())) {
            tracer("COMPLICATION_SUSPECTEE", detail);
            assistant.ecrire(event.patientId(), "Suivi post-opératoire",
                    "Attention docteur, complication suspectée. " + event.motif() + ".");
        } else if (SuiviEvent.PATIENT_SANS_REPONSE.equals(event.type())) {
            tracer("PATIENT_SANS_REPONSE", detail);
            propositions.proposer(proposition(TypeProposition.RELANCER_PATIENT, event.patientId(),
                    event.motif() + ". Appeler le patient pour prendre de ses nouvelles.").build());
        }
    }

    /** Reporter la pose si un rendez-vous tombe avant la nouvelle date, sinon relancer le laboratoire. */
    private void proposerApresRetard(LaboEvent event) {
        String retard = event.typeProthese() + " en retard, nouvelle date estimée : "
                + event.nouvelleDate().format(JOUR) + ". ";
        try {
            Optional<RendezVous> pose = agenda.rendezVousDeLEtape(event.patientId(), event.etapePlanId())
                    .filter(r -> r.debut().toLocalDate().isBefore(event.nouvelleDate()));
            Optional<Creneau> libre = pose.flatMap(r -> premierCreneau(r, event.nouvelleDate()));
            if (libre.isPresent()) {
                propositions.proposer(proposition(TypeProposition.REPORTER_POSE, event.patientId(),
                        retard + "Déplacer le rendez-vous du " + pose.get().debut().format(JOUR_HEURE)
                                + " au " + libre.get().debut().format(JOUR_HEURE) + ".")
                        .rendezVousId(pose.get().id())
                        .nouveauDebut(libre.get().debut())
                        .nouveauFauteuilId(libre.get().fauteuilId())
                        .build());
                return;
            }
        } catch (AgendaIndisponibleException panne) {
            log.warn("[RabbitMQ] retard de la commande {} : agenda injoignable, on propose de relancer le laboratoire",
                    event.commandeId());
        }
        propositions.proposer(proposition(TypeProposition.RELANCER_LABORATOIRE, event.patientId(),
                retard + "Appeler le laboratoire pour confirmer cette date.").build());
    }

    private Optional<Creneau> premierCreneau(RendezVous pose, LocalDate aPartirDu) {
        return agenda.premierCreneau(pose.acteCode(), pose.praticienId(), aPartirDu);
    }

    private Proposition.PropositionBuilder proposition(TypeProposition type, String patientId, String description) {
        return Proposition.builder().type(type).patientId(patientId).titre(type.getTitre())
                .serviceCible(type.getServiceCible()).description(description);
    }

    private void tracer(String action, String detail) {
        audit.enregistrer(action, "systeme", null, null, detail);
        log.info("[RabbitMQ] {} : {}", action, detail);
    }

    /** La clé est enregistrée dans la même transaction que l'effet : les deux réussissent, ou aucun. */
    private boolean dejaTraite(String type, Long id, LocalDateTime date) {
        String cle = type + "|" + id + "|" + date;
        if (traites.existsById(cle)) {
            log.info("[RabbitMQ] {} déjà traité, message ignoré (idempotence)", cle);
            return true;
        }
        traites.save(new EvenementTraite(cle));
        return false;
    }
}
