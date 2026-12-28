package tn.esprit.dentalcare.suivi.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.suivi.dto.SuiviRequest;
import tn.esprit.dentalcare.suivi.entity.Protocole;
import tn.esprit.dentalcare.suivi.entity.QuestionSuivi;
import tn.esprit.dentalcare.suivi.repository.ProtocoleRepository;
import tn.esprit.dentalcare.suivi.repository.SuiviRepository;
import tn.esprit.dentalcare.suivi.service.SuiviService;

import java.util.ArrayList;
import java.util.List;

/**
 * Initialiseur de données de démonstration au démarrage.
 * Insère le protocole DEVITALISATION si la base est vide, et le protocole EXTRACTION s'il manque.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private static final String CONSIGNES = "Prendre les antalgiques prescrits en cas de douleur. "
            + "Éviter de mâcher des aliments durs du côté traité pendant 48 heures. "
            + "Pratiquer un brossage délicat de la zone opérée. "
            + "En cas de gonflement ou de douleur aiguë persistante, contacter la clinique dentaire immédiatement.";
    private final ProtocoleRepository protocoleRepository;
    private final SuiviRepository suiviRepository;
    private final SuiviService suiviService;

    public DataInitializer(ProtocoleRepository protocoleRepository,
                           SuiviRepository suiviRepository,
                           SuiviService suiviService) {
        this.protocoleRepository = protocoleRepository;
        this.suiviRepository = suiviRepository;
        this.suiviService = suiviService;
    }

    @Override
    public void run(String... args) {
        boolean baseVide = protocoleRepository.count() == 0;
        if (baseVide) {
            Protocole devitalisation = protocoleRepository.save(protocole("DEVITALISATION", CONSIGNES));
            log.info("Protocole DEVITALISATION inséré avec succès (ID: {}).", devitalisation.getId());
            if (suiviRepository.count() == 0) {
                suiviService.openSuivi(new SuiviRequest("patient-ahmed", 101L, devitalisation.getId()));
                log.info("Suivi de démonstration ouvert pour patient-ahmed (acte 101).");
            }
        }
        // Le plan attend aussi la cicatrisation après une extraction : sans protocole, aucun suivi ne s'ouvrait.
        // Aucune valeur propre à l'extraction n'est définie dans la conception : ce sont celles de la dévitalisation.
        if (!protocoleRepository.existsByActeCode("EXTRACTION")) {
            protocoleRepository.save(protocole("EXTRACTION", "Exemple à valider par un praticien. " + CONSIGNES));
            log.info("Protocole EXTRACTION inséré : exemple à valider par un praticien.");
        }
    }

    private static Protocole protocole(String acteCode, String consignes) {
        Protocole protocole = new Protocole(acteCode, new ArrayList<>(List.of(1, 3)), consignes);
        protocole.addQuestion(new QuestionSuivi("Quelle est l'intensité de votre douleur de 0 à 10 ?", 7));
        return protocole;
    }
}
