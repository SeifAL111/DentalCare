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
 * avec trois routing keys : {@code plan.accepte}, {@code plan.etape.realisee}, {@code plan.abandonne}.
 *
 * <p>Une seule queue pour les trois : une queue garde l'ordre d'arrivée. Avec trois queues, après un
 * arrêt de l'agenda, « étape réalisée » pourrait être traité avant « plan accepté ».
 */
@Configuration
public class RabbitMQConfig {

    public static final String QUEUE = "agenda.plans";

    @Bean
    public TopicExchange planEventsExchange(
            @Value("${dentalcare.rabbitmq.exchange:dentalcare.plan.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue plansQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding planAccepteBinding(Queue plansQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansQueue).to(planEventsExchange).with(PlanEvent.PLAN_ACCEPTE);
    }

    @Bean
    public Binding etapeRealiseeBinding(Queue plansQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansQueue).to(planEventsExchange).with(PlanEvent.ETAPE_REALISEE);
    }

    @Bean
    public Binding planAbandonneBinding(Queue plansQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansQueue).to(planEventsExchange).with(PlanEvent.PLAN_ABANDONNE);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
