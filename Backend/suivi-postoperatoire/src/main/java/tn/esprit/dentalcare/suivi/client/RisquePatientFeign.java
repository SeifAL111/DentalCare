package tn.esprit.dentalcare.suivi.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class RisquePatientFeign implements RisquePatient {

    private static final Logger log = LoggerFactory.getLogger(RisquePatientFeign.class);

    private final DossierMedicalClient client;

    public RisquePatientFeign(DossierMedicalClient client) {
        this.client = client;
    }

    @Override
    public boolean protocoleRenforce(String patientId, String acteCode) {
        try {
            FacteursRisque facteurs = client.facteurs(patientId, acteCode);
            return facteurs != null && facteurs.protocoleRenforce();
        } catch (RuntimeException indisponible) {
            log.warn("Dossier médical injoignable, protocole standard conservé pour {} : {}",
                    patientId, indisponible.getMessage());
            return false;
        }
    }
}
