package tn.esprit.dentalcare.coordination.ia;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.esprit.dentalcare.coordination.client.PlanIndisponibleException;
import tn.esprit.dentalcare.coordination.client.PlanPort;
import tn.esprit.dentalcare.coordination.client.PlanPort.Etape;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.service.PropositionService;

/** La note du dentiste devient un plan proposé. Faux Ollama en HTTP ; Java refuse ce qui n'est pas dans la note. */
@SpringBootTest(properties = {"dentalcare.ia.enabled=true", "dentalcare.ia.delai=1s"})
@DirtiesContext
class AgentCliniqueTest {

    private static final String NOTE = "Détartrage, puis dévitalisation, empreinte et couronne sur la 46.";

    private static final List<String> recues = new CopyOnWriteArrayList<>();
    private static final HttpServer ollama = demarrer();
    private static volatile int statut;
    private static volatile String reponse;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private PropositionService propositions;
    @Autowired
    private Resilience4JCircuitBreakerFactory disjoncteurs;
    @MockitoBean
    private PlanPort plans;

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
        disjoncteurs.getCircuitBreakerRegistry().getAllCircuitBreakers().forEach(d -> d.reset());
        when(plans.actesDuCatalogue()).thenReturn(Set.of("DETARTRAGE", "DEVIT", "EMPREINTE", "POSE_COURONNE", "EXTRACTION"));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    /** « DEVIT 46, DETARTRAGE 0 » devient la réponse JSON du modèle. */
    private static void reponse(String... etapes) {
        reponse = "{\"etapes\": [" + String.join(", ", List.of(etapes).stream().map(e -> e.split(" "))
                .map(e -> "{\"acte\": \"" + e[0] + "\", \"dent\": " + e[1] + "}").toList()) + "]}";
    }

    private ResultActions dicter(String patient, String note) throws Exception {
        return MockMvcBuilders.webAppContextSetup(context).build().perform(post("/api/assistant/plans")
                .contentType(MediaType.APPLICATION_JSON).content("{\"patientId\":\"" + patient + "\",\"note\":\"" + note + "\"}"));
    }

    private List<PropositionResponse> de(String patient) {
        return propositions.lister(null).stream().filter(p -> p.patientId().equals(patient)).toList();
    }

    private void refuse(String patient, String note) throws Exception {
        dicter(patient, note).andExpect(status().is(422)).andExpect(jsonPath("$.detail", containsString("à la main")));
        assertEquals(List.of(), de(patient));
    }

    @Test
    void laNoteDevientUnePropositionPuisUnBrouillon() throws Exception {
        reponse("DETARTRAGE 0", "DEVIT 46", "POSE_COURONNE 46", "EMPREINTE 46"); // empreinte après la couronne : Java remet l'ordre
        dicter("C-OK", NOTE).andExpect(status().isCreated()).andExpect(jsonPath("$.origine").value("IA"));

        PropositionResponse p = de("C-OK").get(0);
        assertEquals("Créer ce plan de traitement", p.titre());
        assertTrue(p.description().contains("1. DETARTRAGE, 2. DEVIT dent 46, 3. EMPREINTE dent 46, 4. POSE_COURONNE dent 46"), p.description());
        assertTrue(p.description().contains(NOTE));
        assertFalse(recues.get(0).contains("C-OK"), "le modèle ne reçoit pas l'identité du patient");
        verify(plans, never()).creerBrouillon(any(), any());

        List<Etape> etapes = List.of(new Etape("DETARTRAGE", null), new Etape("DEVIT", 46), new Etape("EMPREINTE", 46), new Etape("POSE_COURONNE", 46));
        when(plans.creerBrouillon("C-OK", etapes)).thenReturn(77L);
        PropositionResponse approuvee = propositions.decider(p.id(), StatutProposition.APPROUVEE, "dentiste");
        assertEquals("Brouillon du plan n° 77 créé.", approuvee.resultat());
        assertEquals(OrigineProposition.IA, approuvee.origine());
    }

    @Test
    void javaRefuseCeQuiNEstPasDansLaNote() throws Exception {
        reponse("DEVIT 35", "POSE_COURONNE 35");
        refuse("C-ACTE", "Pulpite sur la 35, dévitalisation.");        // couronne inventée
        reponse("EXTRACTION 47");
        refuse("C-DENT", "Extraction de la 48.");                      // dent inventée
        reponse("EXTRACTION 18");
        refuse("C-OUBLI", "Extraction de la 18 et de la 28.");         // dent oubliée
        reponse("EXTRACTION 18");
        refuse("C-OUBLI2", "Détartrage et extraction de la 18.");      // acte oublié
        reponse("EXTRACTION 19");
        refuse("C-FDI", "Extraction de la 19.");                       // la dent 19 n'existe pas
    }

    /** Le mot « couronne » est dans la note, mais pour dire non : Java ne sait pas le vérifier, donc il refuse. */
    @Test
    void uneNoteAvecUneNegationNEstPasEnvoyeeAuModele() throws Exception {
        reponse("DEVIT 36", "POSE_COURONNE 36");
        refuse("C-NEGATION", "Pas de couronne sur la 36, dévitalisation de la 36.");
        refuse("C-DEJA", "Couronne et dévitalisation de la 36, déjà faites.");
        assertEquals(List.of(), recues);
    }

    @Test
    void unActeAbsentDuCatalogueEstRefuse() throws Exception {
        when(plans.actesDuCatalogue()).thenReturn(Set.of("DETARTRAGE"));
        reponse("EXTRACTION 18");
        refuse("C-CATALOGUE", "Extraction de la 18.");
    }

    @Test
    void sansModele_leDentisteEcritLePlanALaMain() throws Exception {
        statut = 500;
        reponse("EXTRACTION 18");
        refuse("C-PANNE", "Extraction de la 18.");
    }

    @Test
    void siPlanTraitementEstArrete_laPropositionResteEnAttente() throws Exception {
        reponse("EXTRACTION 18");
        dicter("C-503", "Extraction de la 18.").andExpect(status().isCreated());
        Long id = de("C-503").get(0).id();
        when(plans.creerBrouillon(any(), any())).thenThrow(new PlanIndisponibleException());
        assertThrows(PlanIndisponibleException.class, () -> propositions.decider(id, StatutProposition.APPROUVEE, "dentiste"));
        assertEquals(StatutProposition.EN_ATTENTE, propositions.trouver(id).statut());
    }

    @Test
    void unAssistantNApprouvePasUnPlan() throws Exception {
        reponse("EXTRACTION 18");
        dicter("C-ASSISTANT", "Extraction de la 18.").andExpect(status().isCreated());
        Long id = de("C-ASSISTANT").get(0).id();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("a", "", "ROLE_assistant"));
        assertThrows(AccessDeniedException.class, () -> propositions.decider(id, StatutProposition.APPROUVEE, "assistant"));
        verify(plans, never()).creerBrouillon(any(), any());
    }
}
