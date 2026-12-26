package tn.esprit.dentalcare.coordination.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.service.EvenementService;

/** Consumer RabbitMQ : prothèse prête ou en retard. */
@Component
public class LaboEventListener {

    private final EvenementService service;

    public LaboEventListener(EvenementService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_LABO)
    public void onLaboEvent(LaboEvent event) {
        service.traiter(event);
    }
}
