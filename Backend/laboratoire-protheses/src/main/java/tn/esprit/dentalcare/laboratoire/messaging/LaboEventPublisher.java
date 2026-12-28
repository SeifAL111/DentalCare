package tn.esprit.dentalcare.laboratoire.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producer RabbitMQ du laboratoire. L'envoi se fait <b>après le commit</b> : on n'annonce jamais un
 * fait annulé. Si RabbitMQ est arrêté, l'opération reste valide et l'échec est journalisé.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LaboEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void apresCommit(LaboEvent event) {
        publier(event);
    }

    /** Renvoie false si RabbitMQ n'a pas reçu le message. */
    public boolean publier(LaboEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_LABO, event.type(), event);
            log.info("[RabbitMQ] {} publié (commande {}, plan {})", event.type(), event.commandeId(), event.planId());
            return true;
        } catch (AmqpException ex) {
            log.warn("[RabbitMQ] broker indisponible, {} non publié (commande {}, plan {}) : {}",
                    event.type(), event.commandeId(), event.planId(), ex.getMessage());
            return false;
        }
    }
}
