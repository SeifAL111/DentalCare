package tn.esprit.dentalcare.coordination.service;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.dentalcare.coordination.client.AgendaIndisponibleException;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.ia.AgentLaboratoire;
import tn.esprit.dentalcare.coordination.messaging.LaboEvent;

/**
 * Cherche où déplacer la pose quand une prothèse est en retard : d'abord l'agent, sinon la règle fixe
 * (premier créneau libre). Pas de @Transactional ici : l'agenda et le modèle peuvent être lents, et une
 * transaction garderait une connexion à la base pendant toute l'attente.
 */
@Service
public class ReportPoseService {

    /** Le rendez-vous à déplacer, le créneau proposé, et qui l'a choisi. */
    public record Report(RendezVous pose, Creneau creneau, OrigineProposition origine, String raison) {
    }

    private static final Logger log = LoggerFactory.getLogger(ReportPoseService.class);

    private final AgendaPort agenda;
    private final AgentLaboratoire agent;

    public ReportPoseService(AgendaPort agenda, AgentLaboratoire agent) {
        this.agenda = agenda;
        this.agent = agent;
    }

    /** Vide s'il n'y a pas de rendez-vous à déplacer, pas de créneau libre, ou si l'agenda ne répond pas. */
    public Optional<Report> chercher(LaboEvent retard) {
        try {
            return agenda.rendezVousDeLEtape(retard.patientId(), retard.etapePlanId())
                    .filter(pose -> pose.debut().toLocalDate().isBefore(retard.nouvelleDate()))
                    .flatMap(pose -> parAgent(retard, pose).or(() -> parRegle(retard, pose)));
        } catch (AgendaIndisponibleException panne) {
            log.warn("[RabbitMQ] retard de la commande {} : agenda injoignable, on propose de relancer le laboratoire",
                    retard.commandeId());
            return Optional.empty();
        }
    }

    private Optional<Report> parAgent(LaboEvent retard, RendezVous pose) {
        return agent.choisir(retard, pose)
                .map(conseil -> new Report(pose, conseil.creneau(), OrigineProposition.IA, conseil.raison()));
    }

    private Optional<Report> parRegle(LaboEvent retard, RendezVous pose) {
        return agenda.premierCreneau(pose.acteCode(), pose.praticienId(), retard.nouvelleDate())
                .map(creneau -> new Report(pose, creneau, OrigineProposition.REGLE,
                        "Premier créneau libre à partir de la nouvelle date."));
    }
}
