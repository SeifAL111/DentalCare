package tn.esprit.dentalcare.odontogramme.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Used by tests. The service records the act without calling Dossier Médical. */
@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "false")
public class DossierMedicalHorsLigne implements DossierMedicalPort {

    @Override
    public void verifierConsentement(String patientId, String typeActe) {
    }

    @Override
    public void verifierMedicament(String patientId, String medicament) {
    }
}
