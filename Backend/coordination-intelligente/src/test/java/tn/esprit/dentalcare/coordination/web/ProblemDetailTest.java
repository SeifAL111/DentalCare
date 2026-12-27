package tn.esprit.dentalcare.coordination.web;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;
import tn.esprit.dentalcare.coordination.repository.PropositionRepository;

/** Les erreurs suivent le format Problem Details (RFC 9457), et Swagger annonce les vrais codes. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
        "dentalcare.security.enabled=false"})
class ProblemDetailTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PropositionRepository propositions;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void propositionInconnue404() throws Exception {
        mvc.perform(get("/api/propositions/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Ressource introuvable"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Proposition introuvable : 999999"))
                .andExpect(jsonPath("$.instance").value("/api/propositions/999999"))
                // lu par le front-end
                .andExpect(jsonPath("$.erreur").value("Proposition introuvable : 999999"));
    }

    @Test
    void requeteInvalide400() throws Exception {
        mvc.perform(post("/api/propositions").contentType(MediaType.APPLICATION_JSON).content("{\"titre\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.erreurs.titre").exists())
                .andExpect(jsonPath("$.erreurs.patientId").exists());
        mvc.perform(post("/api/propositions").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("JSON")));
        mvc.perform(get("/api/propositions").param("statut", "INCONNU"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valeur invalide pour statut : INCONNU"));
    }

    @Test
    void secondeDecision409() throws Exception {
        String proposition = mvc.perform(post("/api/propositions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": \"P-PD\", \"serviceCible\": \"AGENDA\", \"titre\": \"Test\", \"description\": \"Test\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(proposition, "$.id");
        mvc.perform(patch("/api/propositions/" + id + "/rejeter")).andExpect(status().isOk());
        mvc.perform(patch("/api/propositions/" + id + "/approuver"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflit"))
                .andExpect(jsonPath("$.erreur").value(containsString("est déjà REJETEE")));
    }

    @Test
    void agendaIndisponible503_laPropositionResteEnAttente() throws Exception {
        // sans agenda dans les tests : AgendaHorsLigne lance AgendaIndisponibleException
        Long id = propositions.save(Proposition.builder().patientId("P-PD-503").serviceCible("AGENDA")
                .titre("Reporter la pose").description("Test").statut(StatutProposition.EN_ATTENTE)
                .creeLe(LocalDateTime.now()).type(TypeProposition.REPORTER_POSE).rendezVousId(5L)
                .nouveauDebut(LocalDateTime.now().plusDays(8)).build()).getId();
        mvc.perform(patch("/api/propositions/" + id + "/approuver"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Service indisponible"))
                .andExpect(jsonPath("$.erreur").exists());
        mvc.perform(get("/api/propositions/" + id)).andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
    }

    @Test
    void swaggerAnnonceLesVraisCodes() throws Exception {
        String doc = mvc.perform(get("/api-docs")).andReturn().getResponse().getContentAsString();
        assertEquals(Set.of("200", "401"), codes(doc, "/api/audit", "get"));
        assertEquals(Set.of("201", "400", "401"), codes(doc, "/api/propositions", "post"));
        assertEquals(Set.of("200", "400", "401", "404", "409", "503"), codes(doc, "/api/propositions/{id}/approuver", "patch"));
        assertEquals(Set.of("201", "400", "401", "404"), codes(doc, "/api/assistant/conversations/{id}/messages", "post"));
        assertEquals("#/components/schemas/ProblemDetail", JsonPath.read(doc,
                "$.paths['/api/propositions/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']"));
    }

    /** Codes annoncés par Swagger pour un endpoint. */
    private static Set<String> codes(String doc, String chemin, String methode) {
        Map<String, Object> reponses = JsonPath.read(doc, "$.paths['" + chemin + "']." + methode + ".responses");
        return new TreeSet<>(reponses.keySet());
    }
}
