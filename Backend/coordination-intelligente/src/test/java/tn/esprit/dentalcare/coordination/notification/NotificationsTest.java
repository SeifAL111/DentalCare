package tn.esprit.dentalcare.coordination.notification;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.messaging.AgendaEvent;
import tn.esprit.dentalcare.coordination.messaging.AgendaEventListener;
import tn.esprit.dentalcare.coordination.messaging.LaboEvent;
import tn.esprit.dentalcare.coordination.messaging.LaboEventListener;
import tn.esprit.dentalcare.coordination.messaging.SuiviEvent;
import tn.esprit.dentalcare.coordination.messaging.SuiviEventListener;
import tn.esprit.dentalcare.coordination.service.PropositionService;

/** Messages au patient, sans e-mail (réglage par défaut) : ils restent visibles dans l'application. */
@SpringBootTest
class NotificationsTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private LaboEventListener labo;
    @Autowired
    private AgendaEventListener agendaListener;
    @Autowired
    private SuiviEventListener suivi;
    @Autowired
    private PropositionService propositions;
    @MockitoBean
    private AgendaPort agenda;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private ResultActions messagesDe(String patient) throws Exception {
        return mvc.perform(get("/api/notifications").param("patientId", patient));
    }

    private PropositionResponse propositionDe(String patient) {
        return propositions.lister(null).stream().filter(p -> p.patientId().equals(patient)).findFirst().orElseThrow();
    }

    @Test
    void uneProthesePretePrevientLePatientUneSeuleFois() throws Exception {
        LaboEvent prete = new LaboEvent("prothese.prete", 1L, 2L, "N-PRETE", "Bridge dents 14 à 16", LocalDate.now(), null, LocalDateTime.now());
        labo.onLaboEvent(prete);
        labo.onLaboEvent(prete);

        messagesDe("N-PRETE").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].contenu").value(containsString("Bridge dents 14 à 16")))
                .andExpect(jsonPath("$[0].statut").value("DANS_APPLICATION"));
    }

    @Test
    void unCreneauLibereNePrevientLePatientQuApresLApprobation() throws Exception {
        agendaListener.onAgendaEvent(new AgendaEvent("creneau.libere", 3L, "SOIN_CARIE", LocalDate.now().plusDays(1).atTime(9, 30),
                "N-OFFRE", LocalDateTime.now().plusMinutes(15), LocalDateTime.now()));
        messagesDe("N-OFFRE").andExpect(jsonPath("$", hasSize(0)));

        PropositionResponse proposition = propositionDe("N-OFFRE");
        assertTrue(proposition.messagePatient().contains("09:30"), proposition.messagePatient());
        PropositionResponse approuvee = propositions.decider(proposition.id(), StatutProposition.APPROUVEE, "ahmed");

        // sans e-mail, le résultat ne doit pas faire croire que le patient a reçu quelque chose
        assertTrue(approuvee.resultat().contains("e-mail non envoyé"), approuvee.resultat());
        messagesDe("N-OFFRE").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].contenu").value(proposition.messagePatient()));
    }

    @Test
    void uneRelanceRefuseeNEcritRienAuPatient() throws Exception {
        suivi.onSuiviEvent(new SuiviEvent("suivi.patient.sans.reponse", 4L, "N-REFUS", 1, "Aucune réponse à J+1", LocalDateTime.now()));
        propositions.decider(propositionDe("N-REFUS").id(), StatutProposition.REJETEE, "ahmed");
        messagesDe("N-REFUS").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void lePatientNEstPasPrevenuSiLAgendaRefuseLeDeplacement() throws Exception {
        LocalDate nouvelle = LocalDate.now().plusDays(7);
        Mockito.when(agenda.rendezVousDeLEtape("N-REPORT", 34L))
                .thenReturn(Optional.of(new RendezVous(5L, "POSE_COURONNE", LocalDate.now().plusDays(2).atTime(9, 0), "PRAT-001")));
        Mockito.when(agenda.premierCreneau("POSE_COURONNE", "PRAT-001", nouvelle))
                .thenReturn(Optional.of(new Creneau(nouvelle.atTime(10, 0), 2L)));
        labo.onLaboEvent(new LaboEvent("prothese.en.retard", 6L, 34L, "N-REPORT", "Bridge dents 14 à 16",
                LocalDate.now().minusDays(1), nouvelle, LocalDateTime.now()));
        Long id = propositionDe("N-REPORT").id();

        doThrow(new IllegalStateException("créneau pris")).when(agenda).deplacer(eq(5L), any(), any());
        assertThrows(IllegalStateException.class, () -> propositions.decider(id, StatutProposition.APPROUVEE, "ahmed"));
        messagesDe("N-REPORT").andExpect(jsonPath("$", hasSize(0)));

        Mockito.reset(agenda);
        assertEquals(StatutProposition.APPROUVEE, propositions.decider(id, StatutProposition.APPROUVEE, "ahmed").statut());
        messagesDe("N-REPORT").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].contenu").value(containsString("10:00")));
    }
}
