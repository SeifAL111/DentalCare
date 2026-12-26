package tn.esprit.dentalcare.agendaclinique.messaging;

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
 * Côté Consumer : agenda-clinique déclare SA queue et la relie à l'exchange de plan-traitement
 * avec la routing key {@code plan.accepte}. Il ne reçoit donc que les plans acceptés.
 */
@Configuration
public class RabbitMQConfig {

    public static final String QUEUE = "agenda.plans-acceptes";

    @Bean
    public TopicExchange planEventsExchange(
            @Value("${dentalcare.rabbitmq.exchange:dentalcare.plan.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue plansAcceptesQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding plansAcceptesBinding(Queue plansAcceptesQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansAcceptesQueue).to(planEventsExchange).with("plan.accepte");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
