package tn.esprit.dentalcare.plantraitement.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producer RabbitMQ du service plan-traitement.
 *
 * <p>Le service métier publie un événement Spring ; cette classe l'envoie à RabbitMQ
 * <b>après le commit</b> de la transaction. Ainsi on n'annonce jamais un fait qui a été annulé
 * (rollback). Si RabbitMQ est arrêté, l'opération métier reste valide : on journalise l'échec
 * au lieu de renvoyer une erreur 500 au client.
 */
@Component
public class PlanEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PlanEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;

    public PlanEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${dentalcare.rabbitmq.exchange:dentalcare.plan.events}") String exchangeName) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publier(PlanEvent event) {
        try {
            // Le Producer publie toujours vers un Exchange, jamais directement vers une Queue.
            rabbitTemplate.convertAndSend(exchangeName, event.type(), event);
            log.info("[RabbitMQ] {} publié pour le plan {} (patient {})",
                    event.type(), event.planId(), event.patientId());
        } catch (AmqpException ex) {
            log.warn("[RabbitMQ] broker indisponible, {} non publié pour le plan {} : {}",
                    event.type(), event.planId(), ex.getMessage());
        }
    }
}
