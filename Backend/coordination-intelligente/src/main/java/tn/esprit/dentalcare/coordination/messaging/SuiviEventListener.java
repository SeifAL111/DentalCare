package tn.esprit.dentalcare.coordination.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.service.EvenementService;

/** Consumer RabbitMQ : complication suspectée ou patient sans réponse. */
@Component
public class SuiviEventListener {

    private final EvenementService service;

    public SuiviEventListener(EvenementService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_SUIVI)
    public void onSuiviEvent(SuiviEvent event) {
        service.traiter(event);
    }
}
