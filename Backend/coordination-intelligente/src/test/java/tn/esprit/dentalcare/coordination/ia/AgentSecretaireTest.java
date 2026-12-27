package tn.esprit.dentalcare.coordination.ia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.esprit.dentalcare.coordination.client.AgendaIndisponibleException;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.service.AssistantService;
import tn.esprit.dentalcare.coordination.service.PropositionService;

/** Un patient écrit : l'agent Secrétaire (faux Ollama en HTTP) comprend la demande, Java cherche et vérifie. */
@SpringBootTest(properties = {"dentalcare.ia.enabled=true", "dentalcare.ia.delai=1s"})
@DirtiesContext
class AgentSecretaireTest {

    private static final LocalDateTime RDV = LocalDate.now().plusDays(3).atTime(9, 0);
    private static final Creneau MATIN = new Creneau(LocalDate.now().plusDays(4).atTime(9, 0), 1L);
    private static final Creneau APRES_MIDI = new Creneau(LocalDate.now().plusDays(4).atTime(15, 0), 2L);

    private static final List<String> recues = new CopyOnWriteArrayList<>();
    private static final HttpServer ollama = demarrer();
    private static volatile int statut;
    private static volatile String reponse;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private PropositionService propositions;
    @Autowired
    private AssistantService assistant;
    @Autowired
    private Resilience4JCircuitBreakerFactory disjoncteurs;
    @MockitoBean
    private AgendaPort agenda;

    private static HttpServer demarrer() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.setExecutor(Executors.newCachedThreadPool());
            s.createContext("/api/chat", echange -> {
                recues.add(new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] octets = """
                        {"model":"test","created_at":"2026-12-27T10:00:00Z","done":true,
                         "message":{"role":"assistant","content":"%s"}}"""
                        .formatted(reponse.replace("\"", "\\\"")).getBytes(StandardCharsets.UTF_8);
                echange.getResponseHeaders().add("Content-Type", "application/json");
                echange.sendResponseHeaders(statut, octets.length);
                echange.getResponseBody().write(octets);
                echange.close();
            });
            s.start();
            return s;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @DynamicPropertySource
    static void adresse(DynamicPropertyRegistry registre) {
        registre.add("spring.ai.ollama.base-url", () -> "http://localhost:" + ollama.getAddress().getPort());
    }

    @AfterAll
    static void arreter() {
        ollama.stop(0);
    }

    @BeforeEach
    void preparer() {
        recues.clear();
        statut = 200;
        reponse("CHANGER_DATE", "INDIFFERENT");
        disjoncteurs.getCircuitBreakerRegistry().getAllCircuitBreakers().forEach(d -> d.reset());
        when(agenda.prochainRendezVous(any())).thenReturn(Optional.of(new RendezVous(5L, "DETARTRAGE", RDV, "PRAT-001")));
        when(agenda.creneauxLibres("DETARTRAGE", "PRAT-001", RDV.toLocalDate().plusDays(1))).thenReturn(List.of(MATIN, APRES_MIDI));
    }

    private static void reponse(String demande, String moment) {
        reponse = "{\"demande\": \"" + demande + "\", \"moment\": \"" + moment + "\"}";
    }

    /** Envoie le message par l'API, puis attend la proposition : l'agent travaille après la réponse 202. */
    private PropositionResponse ecrire(String patient, String message) throws Exception {
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(post("/api/assistant/messages").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":\"" + patient + "\",\"contenu\":\"" + message + "\"}"))
                .andExpect(status().isAccepted());
        for (int i = 0; i < 100; i++) {
            List<PropositionResponse> creees = propositions.lister(null).stream().filter(p -> p.patientId().equals(patient)).toList();
            if (!creees.isEmpty()) {
                assertEquals(1, creees.size());
                return creees.get(0);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("aucune proposition pour " + patient);
    }

    @Test
    void changerDeDate_lAgentComprend_JavaTrouveLeCreneau_unePersonneApprouve() throws Exception {
        reponse("CHANGER_DATE", "APRES_MIDI");
        PropositionResponse p = ecrire("S-DATE", "Je travaille ce jour-là, plutôt l'après-midi ?");

        assertEquals(TypeProposition.REPORTER_POSE, p.type());
        assertEquals("Déplacer le rendez-vous", p.titre());
        assertEquals(OrigineProposition.IA, p.origine());
        assertTrue(p.description().contains("Je travaille ce jour-là"), "la personne qui approuve lit le message d'origine");
        assertFalse(recues.get(0).contains("S-DATE"), "le modèle ne reçoit pas l'identité du patient");
        verify(agenda, never()).deplacer(anyLong(), any(), any());

        propositions.decider(p.id(), StatutProposition.APPROUVEE, "ahmed");
        verify(agenda).deplacer(5L, APRES_MIDI.debut(), APRES_MIDI.fauteuilId());
    }

    @Test
    void unMomentInventeEstIgnore() throws Exception {
        reponse("CHANGER_DATE", "APRES_MIDI");
        PropositionResponse p = ecrire("S-INVENTE", "Je ne suis pas disponible, une autre date ?");
        assertTrue(p.description().contains("à 09:00"), p.description()); // le patient n'a pas parlé de l'après-midi : premier créneau
    }

    @Test
    void uneDouleurNePasseJamaisParLeModele() throws Exception {
        PropositionResponse p = ecrire("S-DOULEUR", "Ma gencive saigne et j'ai de la fièvre");
        assertEquals("Rappeler le patient en priorité", p.titre());
        assertEquals(OrigineProposition.REGLE, p.origine());
        assertEquals(0, recues.size());
    }

    @Test
    void uneAnnulationNAnnuleRienToutSeul() throws Exception {
        reponse("NE_VIENT_PLUS", "INDIFFERENT");
        PropositionResponse p = ecrire("S-ANNULE", "Je ne veux plus venir");
        assertEquals("Confirmer l'annulation avec le patient", p.titre());
        propositions.decider(p.id(), StatutProposition.APPROUVEE, "ahmed");
        verify(agenda, never()).deplacer(anyLong(), any(), any());
    }

    @Test
    void uneQuestionDemandeUneReponse_sansMessageAutomatique() throws Exception {
        reponse("QUESTION_OU_INFO", "INDIFFERENT");
        PropositionResponse p = ecrire("S-QUESTION", "Quel est le prix ?");
        assertEquals("Répondre au patient", p.titre());
        assertNull(p.messagePatient());
        assertTrue(assistant.lister().stream().anyMatch(c -> c.patientId().equals("S-QUESTION")), "le message est gardé");
    }

    @Test
    void sansModele_laRegleLitLesMots() throws Exception {
        statut = 500;
        PropositionResponse p = ecrire("S-PANNE", "Je voudrais déplacer mon rendez-vous, plutôt l'après-midi");
        assertEquals("Déplacer le rendez-vous", p.titre());
        assertEquals(OrigineProposition.REGLE, p.origine());
        assertTrue(p.description().contains("à 15:00"), p.description());
    }

    @Test
    void uneReponseHorsListeEstRefusee() throws Exception {
        reponse("PRESCRIRE", "MATIN");
        assertEquals(OrigineProposition.REGLE, ecrire("S-LISTE", "Une autre date svp").origine());
    }

    @Test
    void sansAgendaOuSansRendezVous_onAppelleLePatient() throws Exception {
        when(agenda.prochainRendezVous("S-SANS-RDV")).thenReturn(Optional.empty());
        when(agenda.prochainRendezVous("S-SANS-AGENDA")).thenThrow(new AgendaIndisponibleException());
        for (String patient : List.of("S-SANS-RDV", "S-SANS-AGENDA")) {
            PropositionResponse p = ecrire(patient, "Une autre date svp");
            assertEquals(TypeProposition.RELANCER_PATIENT, p.type());
            assertEquals("Appeler le patient pour changer la date", p.titre());
        }
    }
}
