package tn.esprit.dentalcare.odontogramme.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producer RabbitMQ de l'odontogramme. L'envoi se fait <b>après le commit</b> : on n'annonce jamais un
 * acte refusé. Si RabbitMQ est arrêté, l'acte reste enregistré et l'échec est journalisé.
 */
@Component
public class ActeEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ActeEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public ActeEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publier(ActeEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_ACTES, event.type(), event);
            log.info("[RabbitMQ] {} publié (acte {}, étape {})", event.type(), event.acteId(), event.etapePlanId());
        } catch (AmqpException ex) {
            log.warn("[RabbitMQ] broker indisponible, {} non publié pour l'acte {} : {}",
                    event.type(), event.acteId(), ex.getMessage());
        }
    }
}
