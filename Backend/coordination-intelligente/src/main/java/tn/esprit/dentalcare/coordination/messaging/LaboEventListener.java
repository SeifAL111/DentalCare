package tn.esprit.dentalcare.coordination.messaging;

import java.util.Optional;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.service.EvenementService;
import tn.esprit.dentalcare.coordination.service.ReportPoseService;
import tn.esprit.dentalcare.coordination.service.ReportPoseService.Report;

/** Consumer RabbitMQ : prothèse prête ou en retard. */
@Component
public class LaboEventListener {

    private final EvenementService service;
    private final ReportPoseService reportPose;

    public LaboEventListener(EvenementService service, ReportPoseService reportPose) {
        this.service = service;
        this.reportPose = reportPose;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_LABO)
    public void onLaboEvent(LaboEvent event) {
        if (service.dejaRecu(event)) {
            return;
        }
        // Le choix du créneau (agenda + modèle) se fait avant la transaction qui enregistre la proposition.
        // Le message est acquitté à la fin : RabbitMQ attend, il ne le renvoie pas.
        Optional<Report> report = LaboEvent.PROTHESE_EN_RETARD.equals(event.type())
                ? reportPose.chercher(event) : Optional.empty();
        service.traiter(event, report);
    }
}
