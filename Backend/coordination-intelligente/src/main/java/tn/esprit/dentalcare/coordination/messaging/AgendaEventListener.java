package tn.esprit.dentalcare.coordination.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.service.EvenementService;

/** Consumer RabbitMQ : un créneau s'est libéré. */
@Component
public class AgendaEventListener {

    private final EvenementService service;

    public AgendaEventListener(EvenementService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_AGENDA)
    public void onAgendaEvent(AgendaEvent event) {
        service.traiter(event);
    }
}
