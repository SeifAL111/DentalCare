package tn.esprit.dentalcare.plantraitement.web;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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

/** Les erreurs suivent le format Problem Details (RFC 9457), et Swagger annonce les vrais codes. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
        "dentalcare.security.enabled=false"})
class ProblemDetailTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void planInconnu404() throws Exception {
        mvc.perform(get("/api/plans/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Ressource introuvable"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Plan not found: 999999"))
                .andExpect(jsonPath("$.instance").value("/api/plans/999999"))
                // lu par les anciens clients
                .andExpect(jsonPath("$.message").value("Plan not found: 999999"));
    }

    @Test
    void validation400ListeTousLesChamps() throws Exception {
        mvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": \"\", \"etapes\": [{\"ordre\": 0, \"acteCode\": \"DEVIT\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Requête invalide"))
                .andExpect(jsonPath("$.erreurs.patientId").exists())
                .andExpect(jsonPath("$.erreurs['etapes[0].ordre']").exists())
                .andExpect(jsonPath("$.detail").value(containsString("patientId : ")));
    }

    @Test
    void jsonIllisibleOuMauvaisTypeDansLUrl400() throws Exception {
        mvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON).content("{\"patientId\": "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString("JSON")));
        mvc.perform(get("/api/plans/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Valeur invalide pour id : abc"));
    }

    @Test
    void regleMetierNonRespectee409() throws Exception {
        String plan = mvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": \"patient-test\", \"etapes\": [{\"ordre\": 1, \"acteCode\": \"DEVIT\", \"dent\": 36}]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(plan, "$.id");
        mvc.perform(patch("/api/plans/" + id + "/accepter"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflit"))
                .andExpect(jsonPath("$.detail").value("Only PROPOSE plans can be accepted"));
        mvc.perform(delete("/api/plans/" + id)).andExpect(status().isNoContent());
    }

    @Test
    void swaggerAnnonceLesVraisCodes() throws Exception {
        String doc = mvc.perform(get("/api-docs")).andReturn().getResponse().getContentAsString();
        assertEquals(Set.of("200", "401"), codes(doc, "/api/plans", "get"));
        assertEquals(Set.of("201", "400", "401", "404", "409"), codes(doc, "/api/plans", "post"));
        assertEquals(Set.of("202", "400", "401", "403", "404", "409"), codes(doc, "/api/plans/{id}/accepter", "patch"));
        assertEquals(Set.of("204", "400", "401", "403", "404", "409"), codes(doc, "/api/plans/{id}", "delete"));
        assertEquals(Set.of("201", "400", "401", "409"), codes(doc, "/api/actes-catalogue", "post"));
        assertEquals("#/components/schemas/ProblemDetail", JsonPath.read(doc,
                "$.paths['/api/plans/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']"));
        // une réponse réussie garde son propre schéma, et la requête a un exemple
        assertTrue(doc.contains("#/components/schemas/PlanResponse"));
        assertEquals("patient-ahmed", JsonPath.read(doc, "$.components.schemas.CreatePlanRequest.properties.patientId.example"));
        assertEquals("bearer", JsonPath.read(doc, "$.components.securitySchemes.keycloak.scheme"));
    }

    /** Codes annoncés par Swagger pour un endpoint. */
    private static Set<String> codes(String doc, String chemin, String methode) {
        Map<String, Object> reponses = JsonPath.read(doc, "$.paths['" + chemin + "']." + methode + ".responses");
        return new TreeSet<>(reponses.keySet());
    }
}
