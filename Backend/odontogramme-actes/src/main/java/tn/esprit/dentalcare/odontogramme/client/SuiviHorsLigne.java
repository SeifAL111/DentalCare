package tn.esprit.dentalcare.odontogramme.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "false")
public class SuiviHorsLigne implements SuiviPort {

    @Override
    public void ouvrirApresActe(String patientId, Long acteId, Long etapePlanId, String typeActe) {
    }
}
