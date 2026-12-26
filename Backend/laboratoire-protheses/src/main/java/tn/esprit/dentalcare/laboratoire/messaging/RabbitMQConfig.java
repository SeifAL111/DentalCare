package tn.esprit.dentalcare.laboratoire.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Le laboratoire est Producer (son exchange) et Consumer (sa queue, reliée à l'exchange des plans).
 * Une seule queue pour les trois événements du plan : une queue garde l'ordre d'arrivée.
 */
@Configuration
@EnableScheduling
public class RabbitMQConfig {

    public static final String EXCHANGE_LABO = "dentalcare.labo.events";
    public static final String QUEUE_PLANS = "labo.plans";
    public static final String QUEUE_ERREURS = "dentalcare.erreurs";

    @Bean
    public TopicExchange laboEventsExchange() {
        return new TopicExchange(EXCHANGE_LABO, true, false);
    }

    @Bean
    public TopicExchange planEventsExchange() {
        return new TopicExchange("dentalcare.plan.events", true, false);
    }

    @Bean
    public Queue plansQueue() {
        return new Queue(QUEUE_PLANS, true);
    }

    @Bean
    public Binding planAccepteBinding(Queue plansQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansQueue).to(planEventsExchange).with(PlanEvent.PLAN_ACCEPTE);
    }

    @Bean
    public Binding planAbandonneBinding(Queue plansQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansQueue).to(planEventsExchange).with(PlanEvent.PLAN_ABANDONNE);
    }

    @Bean
    public Binding acceptationAnnuleeBinding(Queue plansQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansQueue).to(planEventsExchange).with(PlanEvent.ACCEPTATION_ANNULEE);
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

    /** Les messages voyagent en JSON (lisibles dans l'interface de RabbitMQ). */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
