package tn.esprit.dentalcare.suivi.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Côté Consumer : suivi-postoperatoire déclare sa queue, reliée à l'exchange de plan-traitement
 * avec la routing key {@code plan.etape.realisee}, et une deuxième reliée à celui de l'odontogramme.
 * Côté Producer : son propre exchange, pour les complications, les silences et les cicatrisations.
 */
@Configuration
public class RabbitMQConfig {

    public static final String QUEUE = "suivi.etapes-realisees";
    public static final String QUEUE_ACTES = "suivi.actes";
    public static final String QUEUE_ERREURS = "dentalcare.erreurs";
    public static final String EXCHANGE_SUIVI = "dentalcare.suivi.events";

    @Bean
    public TopicExchange suiviEventsExchange() {
        return new TopicExchange(EXCHANGE_SUIVI, true, false);
    }

    @Bean
    public TopicExchange actesEventsExchange() {
        return new TopicExchange("dentalcare.actes.events", true, false);
    }

    @Bean
    public Queue actesQueue() {
        return new Queue(QUEUE_ACTES, true);
    }

    @Bean
    public Binding acteRealiseBinding(Queue actesQueue, TopicExchange actesEventsExchange) {
        return BindingBuilder.bind(actesQueue).to(actesEventsExchange).with(ActeEvent.ACTE_REALISE);
    }

    @Bean
    public TopicExchange planEventsExchange(
            @Value("${dentalcare.rabbitmq.exchange:dentalcare.plan.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue etapesRealiseesQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding etapesRealiseesBinding(Queue etapesRealiseesQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(etapesRealiseesQueue).to(planEventsExchange).with("plan.etape.realisee");
    }

    @Bean
    public Queue erreursQueue() {
        return new Queue(QUEUE_ERREURS, true);
    }

    /** Après les nouvelles tentatives, un message qui échoue toujours est rangé dans une queue à part. */
    @Bean
    public MessageRecoverer messageRecoverer(RabbitTemplate rabbitTemplate) {
        return new RepublishMessageRecoverer(rabbitTemplate, "", QUEUE_ERREURS);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
