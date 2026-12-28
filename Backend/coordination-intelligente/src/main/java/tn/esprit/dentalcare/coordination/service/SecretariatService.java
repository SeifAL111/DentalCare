package tn.esprit.dentalcare.coordination.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.dentalcare.coordination.client.AgendaIndisponibleException;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;
import tn.esprit.dentalcare.coordination.ia.AgentSecretaire;
import tn.esprit.dentalcare.coordination.ia.AgentSecretaire.Lecture;
import tn.esprit.dentalcare.coordination.ia.AgentSecretaire.Moment;

/**
 * Un patient a écrit : chaque message devient une proposition, qu'une personne approuve ou refuse.
 * L'agent comprend la demande ; Java cherche le créneau dans l'agenda.
 */
@Service
public class SecretariatService {

    private static final Logger log = LoggerFactory.getLogger(SecretariatService.class);
    private static final DateTimeFormatter JOUR_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    /** Une urgence ne dépend jamais du modèle : ces mots suffisent, quitte à appeler pour rien. */
    private static final Pattern URGENCE = Pattern.compile(
            "\\b(mal|douleurs?|douloureu\\w*|saigne\\w*|gonfl\\w*|fi[eè]vre|infection|pus|abc[eè]s|cass\\w*|tomb\\w*|urgen\\w*)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);

    private final AgentSecretaire agent;
    private final AgendaPort agenda;
    private final PropositionService propositions;

    public SecretariatService(AgentSecretaire agent, AgendaPort agenda, PropositionService propositions) {
        this.agent = agent;
        this.agenda = agenda;
        this.propositions = propositions;
    }

    /** Après l'enregistrement du message, et dans un autre thread : l'utilisateur n'attend pas le modèle. */
    @Async
    @TransactionalEventListener
    public void traiter(MessagePatientRecu message) {
        if (URGENCE.matcher(message.contenu()).find()) {
            appeler(message, OrigineProposition.REGLE, "Rappeler le patient en priorité",
                    "Bonjour, nous avons lu votre message. La clinique vous appelle dès que possible.", "Mot d'urgence dans le message.");
            return;
        }
        Optional<Lecture> parAgent = agent.lire(message.contenu());
        OrigineProposition origine = parAgent.isPresent() ? OrigineProposition.IA : OrigineProposition.REGLE;
        Lecture lecture = parAgent.orElseGet(() -> AgentSecretaire.parRegle(message.contenu()));
        switch (lecture.demande()) {
            case CHANGER_DATE -> changerDate(message, lecture.moment(), origine);
            case NE_VIENT_PLUS -> appeler(message, origine, "Confirmer l'annulation avec le patient",
                    "Bonjour, nous avons lu votre demande d'annulation. La clinique vous appelle pour la confirmer.", "Le patient ne veut plus venir.");
            case QUESTION_OU_INFO -> appeler(message, origine, "Répondre au patient", null, "Question ou information.");
        }
    }

    private void changerDate(MessagePatientRecu message, Moment moment, OrigineProposition origine) {
        try {
            Optional<RendezVous> rdv = agenda.prochainRendezVous(message.patientId());
            Optional<Creneau> creneau = rdv.flatMap(r -> choisir(
                    agenda.creneauxLibres(r.acteCode(), r.praticienId(), r.debut().toLocalDate().plusDays(1)), moment));
            if (creneau.isPresent()) {
                deplacer(message, rdv.get(), creneau.get(), moment, origine);
                return;
            }
        } catch (AgendaIndisponibleException panne) {
            log.warn("Message de {} : agenda injoignable, on propose d'appeler le patient", message.patientId());
        }
        appeler(message, origine, "Appeler le patient pour changer la date",
                "Bonjour, nous avons lu votre message. La clinique vous appelle pour choisir une autre date.",
                "Pas de rendez-vous à venir, pas de créneau libre, ou agenda arrêté.");
    }

    /** Le premier créneau au moment demandé, sinon le premier créneau libre. */
    private static Optional<Creneau> choisir(List<Creneau> libres, Moment moment) {
        return libres.stream().filter(c -> moment(c.debut()) == moment).findFirst().or(() -> libres.stream().findFirst());
    }

    private static Moment moment(LocalDateTime debut) {
        return debut.getHour() < 12 ? Moment.MATIN : Moment.APRES_MIDI;
    }

    /** Même type que pour une prothèse en retard : l'approbation déplace le rendez-vous dans l'agenda. */
    private void deplacer(MessagePatientRecu message, RendezVous rdv, Creneau creneau, Moment demande, OrigineProposition origine) {
        String avant = rdv.debut().format(JOUR_HEURE);
        String apres = creneau.debut().format(JOUR_HEURE);
        propositions.proposer(base(message, TypeProposition.REPORTER_POSE, origine, "Déplacer le rendez-vous")
                .description("Le patient écrit : « " + message.contenu() + " » Déplacer son rendez-vous du " + avant + " au " + apres + ".")
                .rendezVousId(rdv.id()).nouveauDebut(creneau.debut()).nouveauFauteuilId(creneau.fauteuilId())
                .raison(demande == Moment.INDIFFERENT ? "Le patient veut une autre date. Premier créneau libre après son rendez-vous."
                        : moment(creneau.debut()) == demande ? "Le patient veut une autre date. Premier créneau libre au moment demandé."
                        : "Le patient veut une autre date. Aucun créneau libre au moment demandé : premier créneau libre.")
                .messagePatient("Bonjour, votre rendez-vous du " + avant + " est déplacé au " + apres + ".")
                .build());
    }

    private void appeler(MessagePatientRecu message, OrigineProposition origine, String titre, String messagePatient, String raison) {
        propositions.proposer(base(message, TypeProposition.RELANCER_PATIENT, origine, titre)
                .description("Le patient écrit : « " + message.contenu() + " »")
                .messagePatient(messagePatient).raison(raison)
                .build());
    }

    private static Proposition.PropositionBuilder base(MessagePatientRecu message, TypeProposition type, OrigineProposition origine, String titre) {
        return Proposition.builder().patientId(message.patientId()).type(type).origine(origine).titre(titre)
                .serviceCible("AGENDA");
    }
}
