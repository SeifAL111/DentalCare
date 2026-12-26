package tn.esprit.dentalcare.coordination.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.ConversationRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.repository.PropositionRepository;
import tn.esprit.dentalcare.coordination.service.AssistantService;
import tn.esprit.dentalcare.coordination.service.PropositionService;

/**
 * Manual propositions (written by hand, not by an event), loaded only when the database is empty.
 * One stays EN_ATTENTE so the demo can approve it live.
 */
@Component
public class DonneesDemo implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);

    private final PropositionRepository propositions;
    private final PropositionService propositionService;
    private final AssistantService assistantService;

    public DonneesDemo(PropositionRepository propositions,
                       PropositionService propositionService,
                       AssistantService assistantService) {
        this.propositions = propositions;
        this.propositionService = propositionService;
        this.assistantService = assistantService;
    }

    @Override
    public void run(String... args) {
        if (propositions.count() > 0) {
            return;
        }

        assistantService.ouvrir(new ConversationRequest(
                "patient-ahmed",
                "Couronne dent 36",
                "Le patient souhaite poser la couronne après la dévitalisation."));

        propositionService.creer(new PropositionRequest(
                "patient-ahmed",
                "AGENDA",
                "Créneau pour la couronne 36",
                "Proposer un rendez-vous de 60 minutes pour la pose de couronne."));

        PropositionResponse relance = propositionService.creer(new PropositionRequest(
                "patient-elodie-mercier",
                "LABORATOIRE",
                "Relancer le bridge en retard",
                "La prothèse a dépassé la date promise."));
        propositionService.decider(relance.id(), StatutProposition.APPROUVEE, "praticien-moreau");

        log.info("Données de démo chargées : 1 conversation, 2 propositions");
    }
}
