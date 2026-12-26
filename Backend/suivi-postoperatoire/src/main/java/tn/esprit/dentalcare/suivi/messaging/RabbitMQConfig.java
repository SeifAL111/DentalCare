package tn.esprit.dentalcare.suivi.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Côté Consumer : suivi-postoperatoire déclare sa queue, reliée à l'exchange de plan-traitement
 * avec la routing key {@code plan.etape.realisee}.
 */
@Configuration
public class RabbitMQConfig {

    public static final String QUEUE = "suivi.etapes-realisees";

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
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
