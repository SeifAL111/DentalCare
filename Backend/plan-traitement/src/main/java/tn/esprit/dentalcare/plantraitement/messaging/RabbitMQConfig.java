package tn.esprit.dentalcare.plantraitement.messaging;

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
 * plan-traitement est Producer (son exchange) et Consumer (ses quatre queues).
 *
 * <p>Chaque service producteur a son exchange de type <b>topic</b> : le consommateur choisit les
 * événements qui l'intéressent grâce à la routing key ({@code plan.accepte}, {@code plan.#}...).
 * Le consommateur déclare sa queue et la relie : une queue par producteur, ce qui garde l'ordre.
 */
@Configuration
public class RabbitMQConfig {

    public static final String QUEUE_ACTES = "plan.actes";
    public static final String QUEUE_LABO = "plan.labo";
    public static final String QUEUE_SUIVI = "plan.suivi";
    public static final String QUEUE_AGENDA = "plan.agenda";
    public static final String QUEUE_ERREURS = "dentalcare.erreurs";

    // ---------- Producer ----------

    @Bean
    public TopicExchange planEventsExchange(
            @Value("${dentalcare.rabbitmq.exchange:dentalcare.plan.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    // ---------- Consumer ----------

    @Bean
    public TopicExchange actesEventsExchange() {
        return new TopicExchange("dentalcare.actes.events", true, false);
    }

    @Bean
    public TopicExchange laboEventsExchange() {
        return new TopicExchange("dentalcare.labo.events", true, false);
    }

    @Bean
    public TopicExchange suiviEventsExchange() {
        return new TopicExchange("dentalcare.suivi.events", true, false);
    }

    @Bean
    public Queue actesQueue() {
        return new Queue(QUEUE_ACTES, true);
    }

    @Bean
    public Queue laboQueue() {
        return new Queue(QUEUE_LABO, true);
    }

    @Bean
    public Queue suiviQueue() {
        return new Queue(QUEUE_SUIVI, true);
    }

    @Bean
    public Binding acteRealiseBinding(Queue actesQueue, TopicExchange actesEventsExchange) {
        return BindingBuilder.bind(actesQueue).to(actesEventsExchange).with(ActeEvent.ACTE_REALISE);
    }

    @Bean
    public Binding commandeRefuseeBinding(Queue laboQueue, TopicExchange laboEventsExchange) {
        return BindingBuilder.bind(laboQueue).to(laboEventsExchange).with(LaboEvent.COMMANDE_REFUSEE);
    }

    @Bean
    public Binding cicatrisationBinding(Queue suiviQueue, TopicExchange suiviEventsExchange) {
        return BindingBuilder.bind(suiviQueue).to(suiviEventsExchange).with(SuiviEvent.CICATRISATION_CONFIRMEE);
    }

    @Bean
    public TopicExchange agendaEventsExchange() {
        return new TopicExchange("dentalcare.agenda.events", true, false);
    }

    @Bean
    public Queue agendaQueue() {
        return new Queue(QUEUE_AGENDA, true);
    }

    @Bean
    public Binding reservationRefuseeBinding(Queue agendaQueue, TopicExchange agendaEventsExchange) {
        return BindingBuilder.bind(agendaQueue).to(agendaEventsExchange).with(AgendaEvent.RESERVATION_REFUSEE);
    }

    // ---------- Erreurs et format ----------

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
