package tn.esprit.dentalcare.coordination.ia;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class IaConfig {

    /**
     * Disjoncteur (Resilience4j) réservé au modèle : une réponse trop lente, invalide ou absente compte comme
     * un échec. Après 2 échecs de suite, le modèle n'est plus appelé pendant 30 s et la règle répond tout de suite.
     */
    @Bean
    public Customizer<Resilience4JCircuitBreakerFactory> disjoncteurDuModele(
            @Value("${dentalcare.ia.delai:30s}") Duration delai) {
        return factory -> factory.configure(builder -> builder
                .timeLimiterConfig(TimeLimiterConfig.custom().timeoutDuration(delai).build())
                .circuitBreakerConfig(CircuitBreakerConfig.custom()
                        .slidingWindowSize(2)
                        .minimumNumberOfCalls(2)
                        .failureRateThreshold(100)
                        .waitDurationInOpenState(Duration.ofSeconds(30))
                        .build()), AgentLaboratoire.DISJONCTEUR);
    }
}
