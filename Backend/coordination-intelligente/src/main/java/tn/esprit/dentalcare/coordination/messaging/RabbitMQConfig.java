package tn.esprit.dentalcare.coordination.messaging;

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

/**
 * Côté Consumer : une queue par service écouté (laboratoire, agenda, suivi), chacune reliée à l'exchange
 * de ce service par les routing keys utiles. La coordination ne publie aucun événement.
 */
@Configuration
public class RabbitMQConfig {

    public static final String QUEUE_LABO = "coordination.labo";
    public static final String QUEUE_AGENDA = "coordination.agenda";
    public static final String QUEUE_SUIVI = "coordination.suivi";
    public static final String QUEUE_ERREURS = "dentalcare.erreurs";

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
    public Binding protheseEnRetardBinding(Queue laboQueue, TopicExchange laboEventsExchange) {
        return BindingBuilder.bind(laboQueue).to(laboEventsExchange).with(LaboEvent.PROTHESE_EN_RETARD);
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
    public Binding creneauLibereBinding(Queue agendaQueue, TopicExchange agendaEventsExchange) {
        return BindingBuilder.bind(agendaQueue).to(agendaEventsExchange).with(AgendaEvent.CRENEAU_LIBERE);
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
    public Binding sansReponseBinding(Queue suiviQueue, TopicExchange suiviEventsExchange) {
        return BindingBuilder.bind(suiviQueue).to(suiviEventsExchange).with(SuiviEvent.PATIENT_SANS_REPONSE);
    }

    @Bean
    public Binding controlePrevuBinding(Queue suiviQueue, TopicExchange suiviEventsExchange) {
        return BindingBuilder.bind(suiviQueue).to(suiviEventsExchange).with(SuiviEvent.CONTROLE_PREVU);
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
