package tn.esprit.dentalcare.coordination.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.coordination.domain.EvenementTraite;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;
import tn.esprit.dentalcare.coordination.messaging.AgendaEvent;
import tn.esprit.dentalcare.coordination.messaging.LaboEvent;
import tn.esprit.dentalcare.coordination.messaging.SuiviEvent;
import tn.esprit.dentalcare.coordination.repository.EvenementTraiteRepository;
import tn.esprit.dentalcare.coordination.service.ReportPoseService.Report;

/**
 * Transforme chaque événement reçu en trace d'audit, puis en message ou en proposition. Ce sont des règles
 * fixes, sauf le nouveau rendez-vous d'une pose, choisi par l'agent si possible. Une proposition n'agit jamais seule : une personne doit l'approuver.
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
    private final NotificationService notifications;

    public EvenementService(EvenementTraiteRepository traites, PropositionService propositions,
                            AssistantService assistant, AuditService audit, NotificationService notifications) {
        this.traites = traites;
        this.propositions = propositions;
        this.assistant = assistant;
        this.audit = audit;
        this.notifications = notifications;
    }

    /** Lecture rapide, avant l'appel au modèle : inutile de réfléchir deux fois au même message. */
    @Transactional(readOnly = true)
    public boolean dejaRecu(LaboEvent event) {
        return traites.existsById(cle(event.type(), event.commandeId(), event.date()));
    }

    /** report : où déplacer la pose, cherché avant (voir ReportPoseService). Vide pour les autres événements. */
    public void traiter(LaboEvent event, Optional<Report> report) {
        if (dejaTraite(event.type(), event.commandeId(), event.date())) {
            return;
        }
        if (LaboEvent.PROTHESE_PRETE.equals(event.type())) {
            tracer("PROTHESE_PRETE", event.typeProthese() + " de " + event.patientId() + " est prête");
            assistant.ecrire(event.patientId(), "Prothèse",
                    "Prothèse prête au laboratoire : " + event.typeProthese() + ". La pose peut être planifiée.");
            notifications.prevenir(event.patientId(), "Votre prothèse est prête", "Bonjour, votre prothèse (" + event.typeProthese()
                    + ") est prête. La clinique vous contacte pour le rendez-vous de pose.");
        } else if (LaboEvent.PROTHESE_EN_RETARD.equals(event.type())) {
            tracer("PROTHESE_EN_RETARD", event.typeProthese() + " de " + event.patientId()
                    + ", promise le " + event.datePromesse().format(JOUR));
            proposerApresRetard(event, report);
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
                            + event.offreExpireLe().format(JOUR_HEURE) + ".")
                    .messagePatient("Bonjour, un rendez-vous s'est libéré : " + creneau + ". Répondez à la clinique avant le "
                            + event.offreExpireLe().format(JOUR_HEURE) + " si vous le voulez.")
                    .build());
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
        } else if (SuiviEvent.CONTROLE_PREVU.equals(event.type())) {
            tracer("RAPPEL_CONTROLE", detail);
            // Un e-mail peut être lu par quelqu'un d'autre : ni l'acte ni l'état de santé n'y sont écrits
            notifications.prevenir(event.patientId(), "Rappel de votre contrôle J+" + event.jour(),
                    "Bonjour, c'est le jour de votre contrôle J+" + event.jour() + " après votre soin. "
                            + "Contactez la clinique pour nous dire comment vous allez.");
        } else if (SuiviEvent.PATIENT_SANS_REPONSE.equals(event.type())) {
            tracer("PATIENT_SANS_REPONSE", detail);
            propositions.proposer(proposition(TypeProposition.RELANCER_PATIENT, event.patientId(),
                    event.motif() + ". Appeler le patient pour prendre de ses nouvelles.")
                    .messagePatient("Bonjour, nous n'avons pas reçu votre réponse après votre soin. "
                            + "Contactez la clinique pour nous dire comment vous allez.")
                    .build());
        }
    }

    /** Reporter la pose si un créneau a été trouvé, sinon relancer le laboratoire. */
    private void proposerApresRetard(LaboEvent event, Optional<Report> report) {
        String retard = event.typeProthese() + " en retard, nouvelle date estimée : "
                + event.nouvelleDate().format(JOUR) + ". ";
        if (report.isEmpty()) {
            propositions.proposer(proposition(TypeProposition.RELANCER_LABORATOIRE, event.patientId(),
                    retard + "Appeler le laboratoire pour confirmer cette date.").build());
            return;
        }
        Report r = report.get();
        propositions.proposer(proposition(TypeProposition.REPORTER_POSE, event.patientId(),
                retard + "Déplacer le rendez-vous du " + r.pose().debut().format(JOUR_HEURE)
                        + " au " + r.creneau().debut().format(JOUR_HEURE) + ".")
                .rendezVousId(r.pose().id())
                .nouveauDebut(r.creneau().debut())
                .nouveauFauteuilId(r.creneau().fauteuilId())
                .origine(r.origine())
                .raison(r.raison())
                .messagePatient("Bonjour, votre prothèse sera prête plus tard que prévu. Votre rendez-vous du "
                        + r.pose().debut().format(JOUR_HEURE) + " est déplacé au " + r.creneau().debut().format(JOUR_HEURE) + ".")
                .build());
    }

    private Proposition.PropositionBuilder proposition(TypeProposition type, String patientId, String description) {
        return Proposition.builder().type(type).patientId(patientId).titre(type.getTitre())
                .serviceCible(type.getServiceCible()).description(description).origine(OrigineProposition.REGLE);
    }

    private void tracer(String action, String detail) {
        audit.enregistrer(action, "systeme", null, null, detail);
        log.info("[RabbitMQ] {} : {}", action, detail);
    }

    /** La clé est enregistrée dans la même transaction que l'effet : les deux réussissent, ou aucun. */
    private boolean dejaTraite(String type, Long id, LocalDateTime date) {
        String cle = cle(type, id, date);
        if (traites.existsById(cle)) {
            log.info("[RabbitMQ] {} déjà traité, message ignoré (idempotence)", cle);
            return true;
        }
        traites.save(new EvenementTraite(cle));
        return false;
    }

    private static String cle(String type, Long id, LocalDateTime date) {
        return type + "|" + id + "|" + date;
    }
}
