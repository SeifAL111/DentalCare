package tn.esprit.dentalcare.suivi.messaging;

import java.time.LocalDate;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import tn.esprit.dentalcare.suivi.service.SuiviService;

/** Une fois par heure : signale les patients qui n'ont pas répondu au contrôle prévu. */
@Configuration
@EnableScheduling
public class SansReponseJob {

    private final SuiviService suiviService;

    public SansReponseJob(SuiviService suiviService) {
        this.suiviService = suiviService;
    }

    @Scheduled(fixedDelayString = "${suivi.sans-reponse.verification-ms:3600000}",
            initialDelayString = "${suivi.sans-reponse.initial-ms:60000}")
    public void verifier() {
        suiviService.verifierReponses(null, LocalDate.now());
    }
}
