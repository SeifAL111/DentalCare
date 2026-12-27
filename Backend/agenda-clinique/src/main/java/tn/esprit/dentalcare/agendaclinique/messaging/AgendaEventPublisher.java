package tn.esprit.dentalcare.agendaclinique.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producer RabbitMQ de l'agenda. L'envoi se fait <b>après le commit</b> : on n'annonce jamais une
 * annulation qui a échoué. Si RabbitMQ est arrêté, l'annulation reste valide et l'échec est journalisé.
 */
@Component
public class AgendaEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AgendaEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AgendaEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /** Saga : appelé après l'annulation des réservations. Un échec d'envoi fait revenir le message du plan. */
    public void publier(ReservationRefusee refus) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_AGENDA, refus.type(), refus);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publier(AgendaEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_AGENDA, event.type(), event);
            log.info("[RabbitMQ] {} publié (rendez-vous {}, offre à {})",
                    event.type(), event.rendezVousId(), event.patientOffre());
        } catch (AmqpException ex) {
            log.warn("[RabbitMQ] broker indisponible, {} non publié pour le rendez-vous {} : {}",
                    event.type(), event.rendezVousId(), ex.getMessage());
        }
    }
}
