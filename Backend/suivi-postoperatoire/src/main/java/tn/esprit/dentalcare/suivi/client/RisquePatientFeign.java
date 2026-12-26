package tn.esprit.dentalcare.suivi.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class RisquePatientFeign implements RisquePatient {

    private static final Logger log = LoggerFactory.getLogger(RisquePatientFeign.class);

    private final DossierMedicalClient client;
    private final CircuitBreaker disjoncteur;

    public RisquePatientFeign(DossierMedicalClient client, CircuitBreakerFactory<?, ?> disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.create("dossier-medical");
    }

    @Override
    public boolean protocoleRenforce(String patientId, String acteCode) {
        return disjoncteur.run(() -> {
            FacteursRisque facteurs = client.facteurs(patientId, acteCode);
            return facteurs != null && facteurs.protocoleRenforce();
        }, panne -> {
            log.warn("Dossier médical injoignable, protocole standard conservé pour {} : {}",
                    patientId, panne.getMessage());
            return false;
        });
    }
}
