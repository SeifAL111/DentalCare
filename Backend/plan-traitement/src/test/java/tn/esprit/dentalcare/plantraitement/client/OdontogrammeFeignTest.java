package tn.esprit.dentalcare.plantraitement.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** De vraies requêtes HTTP vers un faux odontogramme : dent présente, dent absente, service en panne ou trop lent. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.security.oauth2.client.provider.keycloak.token-uri=http://localhost:1/token", // jamais le vrai Keycloak
        "spring.cloud.openfeign.client.config.default.readTimeout=400"})
@DirtiesContext
class OdontogrammeFeignTest {

    private static final String DENT_48_ABSENTE =
            "{\"patientId\":\"patient-ahmed\",\"dents\":[{\"dent\":36,\"etat\":\"SAINE\"},{\"dent\":48,\"etat\":\"ABSENTE\"}]}";
    /** L'odontogramme ne connaît pas les patients : sans événement, toutes les dents sont saines. */
    private static final String PATIENT_INCONNU = "{\"dents\":[{\"dent\":36,\"etat\":\"SAINE\"},{\"dent\":48,\"etat\":\"SAINE\"}]}";

    private static final List<String> recues = new CopyOnWriteArrayList<>();
    private static final List<String> traces = new CopyOnWriteArrayList<>();
    private static final HttpServer serveur = demarrer();
    private static volatile int statut;
    private static volatile String reponse;
    private static volatile long attente;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Resilience4JCircuitBreakerFactory disjoncteurs;

    @Autowired
    private ObservationRegistry observations;

    @Autowired
    private Tracer tracer;

    private MockMvc mvc;

    private static HttpServer demarrer() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.setExecutor(Executors.newCachedThreadPool());
            s.createContext("/", echange -> {
                recues.add(echange.getRequestURI() + " " + echange.getRequestHeaders().getFirst("Authorization"));
                traces.add(String.valueOf(echange.getRequestHeaders().getFirst("traceparent")));
                try {
                    Thread.sleep(attente);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                byte[] octets = reponse.getBytes(StandardCharsets.UTF_8);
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
        registre.add("spring.cloud.openfeign.client.config.odontogramme-actes.url",
                () -> "http://localhost:" + serveur.getAddress().getPort());
    }

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        disjoncteurs.getCircuitBreakerRegistry().getAllCircuitBreakers().forEach(d -> d.reset());
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                Jwt.withTokenValue("jeton-de-ahmed").header("alg", "RS256").subject("ahmed").build()));
        recues.clear();
        traces.clear();
        statut = 200;
        reponse = DENT_48_ABSENTE;
        attente = 0;
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @AfterAll
    static void arreter() {
        serveur.stop(0);
    }

    private static String etape(String acte, Integer dent) {
        return "{\"ordre\":1,\"acteCode\":\"" + acte + "\",\"dent\":" + dent + "}";
    }

    private org.springframework.test.web.servlet.ResultActions creer(String patient, String etapes) throws Exception {
        return mvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON)
                .content("{\"patientId\":\"" + patient + "\",\"etapes\":[" + etapes + "]}"));
    }

    private int planCree(String etapes) throws Exception {
        String json = creer("patient-ahmed", etapes).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    @Test
    void uneDentPresenteEstAcceptee_avecLeTokenDeLUtilisateur() throws Exception {
        planCree(etape("POSE_COURONNE", 36));
        assertEquals(List.of("/api/odontogrammes/patient-ahmed Bearer jeton-de-ahmed"), recues);
    }

    /** Le disjoncteur lance l'appel dans un autre thread : la trace de la requête doit le suivre (Zipkin). */
    @Test
    void lAppelGardeLaTraceDeLaRequete() throws Exception {
        String trace = Observation.createNotStarted("requete", observations).observeChecked(() -> {
            planCree(etape("POSE_COURONNE", 36));
            return tracer.currentSpan().context().traceId();
        });
        assertEquals(1, traces.size());
        assertTrue(traces.get(0).contains(trace), "trace " + trace + " attendue, reçu : " + traces.get(0));
    }

    @Test
    void uneDentAbsenteEstRefusee409() throws Exception {
        creer("patient-ahmed", etape("POSE_COURONNE", 48))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("POSE_COURONNE impossible : la dent 48 est absente"));
    }

    @Test
    void ajouterOuModifierUneEtapeEstVerifieAussi() throws Exception {
        int plan = planCree("");
        mvc.perform(post("/api/plans/" + plan + "/etapes").contentType(MediaType.APPLICATION_JSON).content(etape("DEVIT", 48)))
                .andExpect(status().isConflict());
        String json = mvc.perform(post("/api/plans/" + plan + "/etapes").contentType(MediaType.APPLICATION_JSON)
                .content(etape("DEVIT", 36))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int etape = JsonPath.read(json, "$.id");
        mvc.perform(put("/api/plans/" + plan + "/etapes/" + etape).contentType(MediaType.APPLICATION_JSON).content(etape("DEVIT", 48)))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/plans/" + plan + "/etapes/" + etape)).andExpect(jsonPath("$.dent").value(36));
    }

    /** La dent a pu être extraite après l'écriture du brouillon : on vérifie de nouveau avant de proposer. */
    @Test
    void proposerVerifieDeNouveau() throws Exception {
        reponse = PATIENT_INCONNU;
        int plan = planCree(etape("EXTRACTION", 48));
        reponse = DENT_48_ABSENTE;
        mvc.perform(patch("/api/plans/" + plan + "/proposer")).andExpect(status().isConflict());
        mvc.perform(get("/api/plans/" + plan)).andExpect(jsonPath("$.statut").value("BROUILLON"));
    }

    @Test
    void unPatientInconnuEstAccepte() throws Exception {
        reponse = PATIENT_INCONNU;
        creer("patient-nouveau", etape("POSE_COURONNE", 48)).andExpect(status().isCreated());
    }

    @Test
    void sansNumeroDeDentIlNYAPasDAppel() throws Exception {
        planCree(etape("DETARTRAGE", null));
        assertTrue(recues.isEmpty());
    }

    @Test
    void odontogrammeEnPanne_lePlanEstAccepte() throws Exception {
        statut = 503;
        int plan = planCree(etape("POSE_COURONNE", 48));
        mvc.perform(patch("/api/plans/" + plan + "/proposer")).andExpect(status().isOk());
    }

    @Test
    void odontogrammeTropLent_lePlanEstAccepte() throws Exception {
        attente = 1500;
        long debut = System.currentTimeMillis();
        planCree(etape("POSE_COURONNE", 48));
        assertTrue(System.currentTimeMillis() - debut < 1400, "le service n'attend pas la réponse");
    }
}
