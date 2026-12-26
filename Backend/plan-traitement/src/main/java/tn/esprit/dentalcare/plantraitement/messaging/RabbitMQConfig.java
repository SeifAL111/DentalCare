package tn.esprit.dentalcare.plantraitement.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Côté Producer : on déclare seulement l'Exchange.
 * Comme vu en cours, ce sont les Consumers qui déclarent leurs Queues et leurs bindings.
 *
 * <p>Exchange de type <b>topic</b> : chaque consommateur choisit les événements qui l'intéressent
 * grâce à la routing key ({@code plan.accepte}, {@code plan.etape.realisee}, {@code plan.abandonne}, {@code plan.#}...).
 */
@Configuration
public class RabbitMQConfig {

    @Bean
    public TopicExchange planEventsExchange(
            @Value("${dentalcare.rabbitmq.exchange:dentalcare.plan.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    /** Les messages voyagent en JSON (lisibles dans l'interface de RabbitMQ). */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
