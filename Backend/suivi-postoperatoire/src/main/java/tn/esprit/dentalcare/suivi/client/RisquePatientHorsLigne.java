package tn.esprit.dentalcare.suivi.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "false")
public class RisquePatientHorsLigne implements RisquePatient {

    @Override
    public boolean protocoleRenforce(String patientId, String acteCode) {
        return false;
    }
}
