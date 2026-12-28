package tn.esprit.dentalcare.odontogramme.client;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class SuiviFeign implements SuiviPort {

    private static final Logger log = LoggerFactory.getLogger(SuiviFeign.class);

    private final SuiviClient client;
    private final CircuitBreaker disjoncteur;

    public SuiviFeign(SuiviClient client, CircuitBreakerFactory<?, ?> disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.create("suivi-postoperatoire");
    }

    @Override
    public void ouvrirApresActe(String patientId, Long acteId, Long etapePlanId, String typeActe) {
        disjoncteur.run(() -> {
            ouvrirSuivi(patientId, acteId, etapePlanId, typeActe);
            return null;
        }, panne -> {
            log.warn("Suivi post-opératoire injoignable après l'acte {} : {}", acteId, panne.getMessage());
            return null;
        });
    }

    private void ouvrirSuivi(String patientId, Long acteId, Long etapePlanId, String typeActe) {
        List<AvisDossier.Protocole> protocoles = client.protocoles();
        Long protocoleId = protocoles == null ? null : protocoles.stream()
                .filter(protocole -> typeActe.equals(protocole.acteCode()))
                .map(AvisDossier.Protocole::id)
                .findFirst()
                .orElse(null);
        if (protocoleId == null) {
            log.info("Aucun protocole de suivi pour {}", typeActe);
            return;
        }
        client.ouvrir(new AvisDossier.OuvertureSuivi(patientId, acteId, protocoleId, etapePlanId));
        log.info("Suivi ouvert pour {} après l'acte {}", patientId, acteId);
    }
}
