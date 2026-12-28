package tn.esprit.dentalcare.plantraitement.client;

import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Service lancé seul (dentalcare.feign.enabled=false) : l'état des dents n'est pas vérifié. */
@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "false")
public class OdontogrammeHorsLigne implements OdontogrammePort {

    @Override
    public Set<Integer> dentsAbsentes(String patientId) {
        return Set.of();
    }
}
