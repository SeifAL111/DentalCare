package tn.esprit.dentalcare.odontogramme.client;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class SuiviFeign implements SuiviPort {

    private static final Logger log = LoggerFactory.getLogger(SuiviFeign.class);

    private final SuiviClient client;

    public SuiviFeign(SuiviClient client) {
        this.client = client;
    }

    @Override
    public void ouvrirApresActe(String patientId, Long acteId, String typeActe) {
        try {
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
            client.ouvrir(new AvisDossier.OuvertureSuivi(patientId, acteId, protocoleId));
            log.info("Suivi ouvert pour {} après l'acte {}", patientId, acteId);
        } catch (RuntimeException indisponible) {
            log.warn("Suivi post-opératoire injoignable après l'acte {} : {}", acteId, indisponible.getMessage());
        }
    }
}
