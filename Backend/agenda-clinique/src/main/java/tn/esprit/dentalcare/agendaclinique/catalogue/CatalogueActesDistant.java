package tn.esprit.dentalcare.agendaclinique.catalogue;

import java.util.OptionalInt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Reads the act duration from Plan de Traitement.
 * The local copy is used when the plan does not answer, so the agenda still books appointments.
 */
@Component
@Primary
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class CatalogueActesDistant implements CatalogueActes {

    private static final Logger log = LoggerFactory.getLogger(CatalogueActesDistant.class);

    private final PlanCatalogueClient plan;
    private final CatalogueActesLocal local;
    private final CircuitBreaker disjoncteur;

    public CatalogueActesDistant(PlanCatalogueClient plan, CatalogueActesLocal local,
                                 CircuitBreakerFactory<?, ?> disjoncteurs) {
        this.plan = plan;
        this.local = local;
        this.disjoncteur = disjoncteurs.create("plan-traitement");
    }

    @Override
    public OptionalInt dureeMinutes(String acteCode) {
        return disjoncteur.run(() -> dureeDistante(acteCode), panne -> {
            log.warn("Plan de traitement indisponible pour {} : repli sur la copie locale ({})",
                    acteCode, panne.getMessage());
            return local.dureeMinutes(acteCode);
        });
    }

    private OptionalInt dureeDistante(String acteCode) {
        PlanCatalogueClient.DureeActe acte = plan.parCode(acteCode);
        if (acte == null || acte.dureeMinutes() == null) {
            return local.dureeMinutes(acteCode);
        }
        log.info("Durée de {} lue dans plan-traitement : {} min", acteCode, acte.dureeMinutes());
        return OptionalInt.of(acte.dureeMinutes());
    }
}
