package tn.esprit.dentalcare.agendaclinique.messaging;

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
 * Côté Consumer : agenda-clinique déclare SA queue et la relie à l'exchange de plan-traitement
 * avec quatre routing keys : {@code plan.accepte}, {@code plan.etape.realisee}, {@code plan.abandonne}
 * et {@code plan.acceptation.annulee}.
 *
 * <p>Une seule queue pour les quatre : une queue garde l'ordre d'arrivée. Avec plusieurs queues, après un
 * arrêt de l'agenda, « étape réalisée » pourrait être traité avant « plan accepté ».
 *
 * <p>L'agenda écoute aussi le laboratoire et le suivi (une queue chacun), et publie {@code creneau.libere}
 * sur son propre exchange.
 */
@Configuration
public class RabbitMQConfig {

    public static final String QUEUE = "agenda.plans";
    public static final String QUEUE_LABO = "agenda.labo";
    public static final String QUEUE_SUIVI = "agenda.suivi";
    public static final String QUEUE_ERREURS = "dentalcare.erreurs";
    public static final String EXCHANGE_AGENDA = "dentalcare.agenda.events";

    /** Producer : l'exchange de l'agenda. */
    @Bean
    public TopicExchange agendaEventsExchange() {
        return new TopicExchange(EXCHANGE_AGENDA, true, false);
    }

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
    public Binding acceptationAnnuleeBinding(Queue plansQueue, TopicExchange planEventsExchange) {
        return BindingBuilder.bind(plansQueue).to(planEventsExchange).with(PlanEvent.ACCEPTATION_ANNULEE);
    }

    @Bean
    public TopicExchange laboEventsExchange() {
        return new TopicExchange("dentalcare.labo.events", true, false);
    }

    @Bean
    public Queue laboQueue() {
        return new Queue(QUEUE_LABO, true);
    }

    @Bean
    public Binding prothesePreteBinding(Queue laboQueue, TopicExchange laboEventsExchange) {
        return BindingBuilder.bind(laboQueue).to(laboEventsExchange).with(LaboEvent.PROTHESE_PRETE);
    }

    @Bean
    public TopicExchange suiviEventsExchange() {
        return new TopicExchange("dentalcare.suivi.events", true, false);
    }

    @Bean
    public Queue suiviQueue() {
        return new Queue(QUEUE_SUIVI, true);
    }

    @Bean
    public Binding complicationBinding(Queue suiviQueue, TopicExchange suiviEventsExchange) {
        return BindingBuilder.bind(suiviQueue).to(suiviEventsExchange).with(SuiviEvent.COMPLICATION_SUSPECTEE);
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
