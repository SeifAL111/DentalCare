package tn.esprit.dentalcare.coordination.client;

import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Utilisé par les tests, sans plan-traitement. */
@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "false")
public class PlanHorsLigne implements PlanPort {

    @Override
    public Set<String> actesDuCatalogue() {
        throw new PlanIndisponibleException();
    }

    @Override
    public Long creerBrouillon(String patientId, List<Etape> etapes) {
        throw new PlanIndisponibleException();
    }
}
