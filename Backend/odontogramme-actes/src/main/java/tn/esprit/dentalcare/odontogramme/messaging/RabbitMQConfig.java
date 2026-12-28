package tn.esprit.dentalcare.odontogramme.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Côté Producer : on déclare seulement l'exchange. Les consommateurs déclarent leurs queues. */
@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE_ACTES = "dentalcare.actes.events";

    @Bean
    public TopicExchange actesEventsExchange() {
        return new TopicExchange(EXCHANGE_ACTES, true, false);
    }

    /** Les messages voyagent en JSON (lisibles dans l'interface de RabbitMQ). */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
