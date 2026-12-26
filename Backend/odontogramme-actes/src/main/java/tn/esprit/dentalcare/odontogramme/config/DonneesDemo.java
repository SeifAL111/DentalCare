package tn.esprit.dentalcare.odontogramme.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.odontogramme.domain.Ordonnance;
import tn.esprit.dentalcare.odontogramme.domain.TypeActe;
import tn.esprit.dentalcare.odontogramme.dto.ActeRequest;
import tn.esprit.dentalcare.odontogramme.dto.LigneOrdonnanceDto;
import tn.esprit.dentalcare.odontogramme.repository.ActeRepository;
import tn.esprit.dentalcare.odontogramme.repository.OrdonnanceRepository;
import tn.esprit.dentalcare.odontogramme.service.ActeService;

import java.time.LocalDateTime;
import java.util.stream.Stream;

/**
 * Demo data, loaded at startup only when there is no act yet
 * (disable with odontogramme.seed.enabled=false).
 *
 * The acts go through ActeService, so the seed data obeys the same rules as the API.
 * Patient and dentist ids are the ones used by the Dossier Médical demo data.
 *
 * - patient-ahmed: caries on 46 (10 Sept), filled (24 Sept), wisdom tooth 48 extracted (5 Oct).
 *   Tooth 36 stays SAINE: the live demo records devitalisation, impression and crown on 36.
 * - patient-elodie-mercier: 21 extracted (2 June), implant (15 Sept), crown (20 Nov).
 *   Good for the state at a past date: ABSENTE in July, IMPLANT in October, COURONNE now.
 */
@Component
@ConditionalOnProperty(name = "odontogramme.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DonneesDemo implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);
    private static final String DENTISTE = "praticien-moreau";

    private final ActeRepository acteRepository;
    private final ActeService acteService;
    private final OrdonnanceRepository ordonnances;

    public DonneesDemo(ActeRepository acteRepository, ActeService acteService, OrdonnanceRepository ordonnances) {
        this.acteRepository = acteRepository;
        this.acteService = acteService;
        this.ordonnances = ordonnances;
    }

    @Override
    public void run(String... args) {
        if (acteRepository.count() > 0) {
            log.info("Données de démo déjà présentes : rien à charger");
            return;
        }

        acte("patient-ahmed", 46, TypeActe.DIAGNOSTIC_CARIE, "2026-09-10T09:00:00", "Carie occlusale à l'examen");
        acte("patient-ahmed", 46, TypeActe.SOIN_CARIE, "2026-09-24T10:00:00", "Composite occlusal");
        acte("patient-ahmed", 48, TypeActe.EXTRACTION, "2026-10-05T11:00:00", "Dent de sagesse incluse");

        acte("patient-elodie-mercier", 21, TypeActe.EXTRACTION, "2026-06-02T14:00:00", "Fracture radiculaire");
        acte("patient-elodie-mercier", 21, TypeActe.IMPLANT, "2026-09-15T09:30:00", "Implant 4 x 11 mm");
        acte("patient-elodie-mercier", 21, TypeActe.POSE_COURONNE, "2026-11-20T10:00:00", "Couronne céramique sur implant");

        // Enregistrée directement : la vérification des allergies exige Dossier Médical, peut-être pas encore démarré
        ordonnances.save(new Ordonnance("patient-ahmed", DENTISTE, LocalDateTime.now(), Stream.of(
                new LigneOrdonnanceDto("Paracétamol 1 g", "1 comprimé toutes les 6 heures si douleur", "3 jours"),
                new LigneOrdonnanceDto("Bain de bouche chlorhexidine 0,12 %", "2 rinçages par jour après le brossage", "7 jours"))
                .map(LigneOrdonnanceDto::toEntity).toList()));

        log.info("Données de démo chargées : 6 actes, 1 ordonnance (patient-ahmed, patient-elodie-mercier)");
    }

    private void acte(String patientId, int dent, TypeActe type, String date, String notes) {
        acteService.creer(new ActeRequest(patientId, DENTISTE, dent, type, LocalDateTime.parse(date), null, notes));
    }
}
