package tn.esprit.dentalcare.laboratoire.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.domain.Laboratoire;
import tn.esprit.dentalcare.laboratoire.repository.LaboratoireRepository;
import tn.esprit.dentalcare.laboratoire.service.CommandeProtheseService;

import java.time.LocalDate;

/**
 * One lab and two prosthesis orders, loaded only when the database is empty.
 * The late order is what GET /api/protheses/en-retard shows during the demo.
 */
@Component
public class DonneesDemo implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);

    private final LaboratoireRepository laboratoireRepository;
    private final CommandeProtheseService service;

    public DonneesDemo(LaboratoireRepository laboratoireRepository, CommandeProtheseService service) {
        this.laboratoireRepository = laboratoireRepository;
        this.service = service;
    }

    @Override
    public void run(String... args) {
        if (laboratoireRepository.count() > 0) {
            return;
        }

        Laboratoire lab = service.creerLaboratoire(Laboratoire.builder()
                .nom("Laboratoire Sfax Prothèse")
                .adresse("Route de Tunis, Sfax")
                .telephone("74222111")
                .email("contact@sfax-prothese.tn")
                .build());

        service.creerCommande(CommandeProthese.builder()
                .patientId("patient-ahmed")
                .typeProthese("Couronne céramique dent 36")
                .datePromesse(LocalDate.now().plusDays(7))
                .build(), lab.getId());

        service.creerCommande(CommandeProthese.builder()
                .patientId("patient-elodie-mercier")
                .typeProthese("Bridge 14-16")
                .datePromesse(LocalDate.now().minusDays(3))
                .build(), lab.getId());

        log.info("Données de démo chargées : laboratoire {} et 2 commandes", lab.getId());
    }
}
