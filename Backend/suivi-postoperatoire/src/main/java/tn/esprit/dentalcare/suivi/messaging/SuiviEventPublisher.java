package tn.esprit.dentalcare.suivi.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producer RabbitMQ du suivi. L'envoi se fait <b>après le commit</b> : on n'annonce jamais un fait
 * annulé. Si RabbitMQ est arrêté, la réponse du patient reste enregistrée et l'échec est journalisé.
 */
@Component
public class SuiviEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(SuiviEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public SuiviEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publier(SuiviEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_SUIVI, event.type(), event);
            log.info("[RabbitMQ] {} publié (suivi {}, patient {})", event.type(), event.suiviId(), event.patientId());
        } catch (AmqpException ex) {
            log.warn("[RabbitMQ] broker indisponible, {} non publié pour le suivi {} : {}",
                    event.type(), event.suiviId(), ex.getMessage());
        }
    }
}
