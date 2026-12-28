package tn.esprit.dentalcare.plantraitement.client;

import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class OdontogrammeFeign implements OdontogrammePort {

    private static final Logger log = LoggerFactory.getLogger(OdontogrammeFeign.class);

    private final OdontogrammeClient client;
    private final CircuitBreaker disjoncteur;

    public OdontogrammeFeign(OdontogrammeClient client, CircuitBreakerFactory<?, ?> disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.create("odontogramme-actes");
    }

    /** Repli : sans réponse, aucune dent n'est considérée absente et le plan continue. */
    @Override
    public Set<Integer> dentsAbsentes(String patientId) {
        return disjoncteur.run(() -> client.etatActuel(patientId).dents().stream()
                .filter(d -> "ABSENTE".equals(d.etat()))
                .map(OdontogrammeClient.Dent::dent)
                .collect(Collectors.toSet()), panne -> {
            log.warn("Odontogramme injoignable, état des dents non vérifié pour {} : {}", patientId, panne.toString());
            return Set.of();
        });
    }
}
