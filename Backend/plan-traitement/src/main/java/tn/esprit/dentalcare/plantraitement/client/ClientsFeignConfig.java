package tn.esprit.dentalcare.plantraitement.client;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;

@Configuration
@EnableFeignClients(basePackageClasses = OdontogrammeClient.class)
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class ClientsFeignConfig {

    /**
     * Disjoncteur (Resilience4j) : après 3 appels au moins, si la moitié échoue, le circuit s'ouvre et
     * l'appel distant n'est plus tenté pendant 15 s : le repli répond tout de suite.
     * Les réponses 4xx (ex. 404) sont des réponses métier, pas des pannes : elles sont ignorées.
     */
    @Bean
    public Customizer<Resilience4JCircuitBreakerFactory> disjoncteurParDefaut() {
        return factory -> {
            // Le disjoncteur lance l'appel dans un autre thread : on y copie l'utilisateur connecté (son token)
            // et la trace en cours, pour que Zipkin montre l'appel dans la même requête
            factory.configureExecutorService(ContextExecutorService.wrap(
                    new DelegatingSecurityContextExecutorService(Executors.newCachedThreadPool()),
                    ContextSnapshotFactory.builder().build()));
            factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                    .timeLimiterConfig(TimeLimiterConfig.custom()
                            .timeoutDuration(Duration.ofSeconds(3))
                            .build())
                    .circuitBreakerConfig(CircuitBreakerConfig.custom()
                            .slidingWindowSize(6)
                            .minimumNumberOfCalls(3)
                            .failureRateThreshold(50)
                            .waitDurationInOpenState(Duration.ofSeconds(15))
                            .ignoreExceptions(FeignException.FeignClientException.class)
                            .build())
                    .build());
        };
    }
}
