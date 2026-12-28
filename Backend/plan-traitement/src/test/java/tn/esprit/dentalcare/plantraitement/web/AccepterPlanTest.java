package tn.esprit.dentalcare.plantraitement.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.esprit.dentalcare.plantraitement.domain.StatutPlan;
import tn.esprit.dentalcare.plantraitement.dto.CreatePlanRequest;
import tn.esprit.dentalcare.plantraitement.dto.EtapeRequest;
import tn.esprit.dentalcare.plantraitement.dto.PlanResponse;
import tn.esprit.dentalcare.plantraitement.messaging.AgendaEvent;
import tn.esprit.dentalcare.plantraitement.messaging.EvenementsListener;
import tn.esprit.dentalcare.plantraitement.messaging.LaboEvent;
import tn.esprit.dentalcare.plantraitement.messaging.PlanEvent;
import tn.esprit.dentalcare.plantraitement.service.PlanTraitementService;

/** Le patient accepte lui-même son devis, ou l'équipe enregistre l'accord donné à la clinique. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false"})
class AccepterPlanTest {

    private static final String PATIENT = "patient-accord";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PlanTraitementService service;

    @Autowired
    private EvenementsListener listener;

    @MockitoBean
    private JwtDecoder decodeur;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        jeton(PATIENT, "patient");
        jeton("patient-autre", "patient");
        jeton("dentiste", "dentiste");
        jeton("assistant", "assistant");
        jeton("prothesiste", "prothesiste");
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    /** Le token porte le nom du compte : c'est aussi sa valeur dans ce test. */
    private void jeton(String compte, String role) {
        doReturn(Jwt.withTokenValue(compte).header("alg", "RS256").subject("id-" + compte).claim("preferred_username", compte)
                .claim("resource_access", Map.of("dentalcare-gateway", Map.of("roles", List.of(role)))).build())
                .when(decodeur).decode(compte);
    }

    private Long planPropose() {
        PlanResponse plan = service.create(new CreatePlanRequest(PATIENT, List.of(
                new EtapeRequest(1, "DEVIT", 36), new EtapeRequest(2, "POSE_COURONNE", 36))));
        return service.proposer(plan.id()).id();
    }

    private ResultActions envoyer(String compte, Long plan, String action) throws Exception {
        return mvc.perform(patch("/api/plans/" + plan + "/" + action).header("Authorization", "Bearer " + compte)
                // Un nom écrit dans la requête ne doit jamais servir
                .contentType(MediaType.APPLICATION_JSON).content("{\"acceptePar\": \"quelqu-un-d-autre\", \"accord\": \"CLINIQUE\"}"));
    }

    private void verifierEnvois(String routingKey, int nombre) {
        verify(rabbitTemplate, times(nombre)).convertAndSend(anyString(), eq(routingKey), any(Object.class));
    }

    @Test
    void lePatientAccepteSonPlan_etLaSagaDemarre() throws Exception {
        Long plan = planPropose();

        envoyer(PATIENT, plan, "accepter").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.statut").value("ACCEPTE"))
                .andExpect(jsonPath("$.devis.acceptePar").value(PATIENT))
                .andExpect(jsonPath("$.devis.accord").value("PATIENT"))
                .andExpect(jsonPath("$.devis.accepteLe").isNotEmpty());

        verifierEnvois("plan.accepte", 1);
    }

    @Test
    void unPatientNAcceptePasLePlanDUnAutre() throws Exception {
        Long plan = planPropose();

        envoyer("patient-autre", plan, "accepter").andExpect(status().isForbidden());

        assertEquals(StatutPlan.PROPOSE, service.getById(plan).statut());
        verifierEnvois("plan.accepte", 0);
    }

    @Test
    void unPatientNeGagneAucuneAutreEcriture() throws Exception {
        Long plan = planPropose();
        envoyer(PATIENT, plan, "accepter?reserver=true").andExpect(status().isForbidden());
        for (String action : List.of("proposer", "demarrer", "abandonner", "reserver-seances")) {
            envoyer(PATIENT, plan, action).andExpect(status().isForbidden());
        }
        assertEquals(StatutPlan.PROPOSE, service.getById(plan).statut());
    }

    @Test
    void leProthesisteNAcceptePas() throws Exception {
        envoyer("prothesiste", planPropose(), "accepter").andExpect(status().isForbidden());
    }

    @Test
    void lEquipeEnregistreUnAccordDonneALaClinique_avecSonNom() throws Exception {
        for (String membre : List.of("dentiste", "assistant")) {
            envoyer(membre, planPropose(), "accepter").andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.devis.acceptePar").value(membre))
                    .andExpect(jsonPath("$.devis.accord").value("CLINIQUE"));
        }
    }

    @Test
    void siLaSagaAnnule_lAccordEstEfface() throws Exception {
        Long plan = planPropose();
        envoyer(PATIENT, plan, "accepter").andExpect(status().isAccepted());

        listener.onLaboEvent(new LaboEvent("prothese.commande.refusee", plan, "Aucun laboratoire n'accepte de commande"));

        PlanResponse annule = service.getById(plan);
        assertEquals(StatutPlan.PROPOSE, annule.statut());
        assertNull(annule.devis().accepteLe());
        assertNull(annule.devis().acceptePar());
        assertNull(annule.devis().accord());
    }

    @Test
    void lEquipeReserveLesSeancesApresLAccordDuPatient() throws Exception {
        Long plan = planPropose();
        envoyer("dentiste", plan, "reserver-seances").andExpect(status().isConflict()); // pas encore accepté
        envoyer(PATIENT, plan, "accepter").andExpect(status().isAccepted());

        envoyer("assistant", plan, "reserver-seances").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.devis.acceptePar").value(PATIENT));

        ArgumentCaptor<Object> messages = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, times(2)).convertAndSend(anyString(), eq("plan.accepte"), messages.capture());
        assertEquals(List.of(false, true),
                messages.getAllValues().stream().map(m -> ((PlanEvent) m).reserverSeances()).toList());
    }

    /** Aucun créneau : l'équipe réserve à la main, mais l'accord du patient reste valable. */
    @Test
    void siLAgendaRefuseApresLAccord_lAccordDuPatientReste() throws Exception {
        Long plan = planPropose();
        envoyer(PATIENT, plan, "accepter").andExpect(status().isAccepted());
        envoyer("dentiste", plan, "reserver-seances").andExpect(status().isAccepted());
        AgendaEvent refus = new AgendaEvent("agenda.reservation.refusee", plan, "Aucun créneau libre pour DEVIT");

        listener.onAgendaEvent(refus);
        listener.onAgendaEvent(refus); // livré deux fois

        PlanResponse garde = service.getById(plan);
        assertEquals(StatutPlan.ACCEPTE, garde.statut());
        assertEquals(PATIENT, garde.devis().acceptePar());
        assertTrue(garde.motifRefusAgenda().contains("DEVIT"));
        verify(rabbitTemplate, never()).convertAndSend(anyString(), eq("plan.acceptation.annulee"), any(Object.class));
    }
}
