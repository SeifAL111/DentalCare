package tn.esprit.dentalcare.suivi.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Modification d'un protocole, erreurs au format Problem Details sans texte interne, codes annoncés dans Swagger. */
@SpringBootTest(properties = "eureka.client.enabled=false")
class ProtocoleApiTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private JwtDecoder decodeur;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        for (String role : List.of("admin", "dentiste")) {
            doReturn(Jwt.withTokenValue("jeton").header("alg", "RS256").subject("test").claim("preferred_username", "test")
                    .claim("resource_access", Map.of("dentalcare-gateway", Map.of("roles", List.of(role))))
                    .build()).when(decodeur).decode(role);
        }
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    private static MockHttpServletRequestBuilder avec(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("Authorization", "Bearer " + role).contentType(MediaType.APPLICATION_JSON);
    }

    private static String protocole(String acte, String jours, String... questions) {
        StringBuilder q = new StringBuilder();
        for (String libelleEtSeuil : questions) {
            String[] x = libelleEtSeuil.split("=");
            q.append(q.isEmpty() ? "" : ", ").append("{\"libelle\": \"%s\", \"seuilAlerte\": %s}".formatted(x[0], x[1]));
        }
        return "{\"acteCode\": \"%s\", \"jours\": %s, \"consignes\": \"Consignes de test\", \"questions\": [%s]}".formatted(acte, jours, q);
    }

    private String creer(String chemin, String json) throws Exception {
        return mvc.perform(avec(post(chemin), "dentiste").content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void modifierUnProtocole() throws Exception {
        String cree = creer("/api/protocoles", protocole("TEST_A", "[1, 3]", "Douleur=7", "Gonflement=5"));
        Integer id = JsonPath.read(cree, "$.id");
        Integer douleur = JsonPath.read(cree, "$.questions[0].id");

        mvc.perform(avec(put("/api/protocoles/" + id), "dentiste").content(protocole("TEST_A", "[1, 7]", "Douleur=6", "Saignement=4")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jours[1]").value(7))
                .andExpect(jsonPath("$.questions.length()").value(2))
                .andExpect(jsonPath("$.questions[0].id").value(douleur)) // même question, nouveau seuil
                .andExpect(jsonPath("$.questions[0].seuilAlerte").value(6))
                .andExpect(jsonPath("$.questions[1].libelle").value("Saignement"));
        mvc.perform(avec(get("/api/protocoles/" + id), "dentiste"))
                .andExpect(jsonPath("$.questions.length()").value(2))
                .andExpect(jsonPath("$.jours[1]").value(7));

        mvc.perform(avec(put("/api/protocoles/" + id), "dentiste").content(protocole("DEVITALISATION", "[1]", "Douleur=6")))
                .andExpect(status().isConflict()); // un seul protocole par acte
        mvc.perform(avec(put("/api/protocoles/" + id), "dentiste").content(protocole("TEST_A", "[0]", "Douleur=6")))
                .andExpect(status().isBadRequest());
        mvc.perform(avec(put("/api/protocoles/" + id), "dentiste").content(protocole("TEST_A", "[1]", "Douleur=6", "Douleur=7")))
                .andExpect(status().isBadRequest());
        mvc.perform(avec(put("/api/protocoles/999999"), "dentiste").content(protocole("TEST_Z", "[1]", "Douleur=6")))
                .andExpect(status().isNotFound());
        mvc.perform(avec(delete("/api/protocoles/" + id), "admin")).andExpect(status().isNoContent());
    }

    /** Les réponses d'un patient ne disparaissent pas quand le protocole change. */
    @Test
    void unProtocoleUtiliseGardeSonHistorique() throws Exception {
        String cree = creer("/api/protocoles", protocole("TEST_B", "[1, 3]", "Douleur=7"));
        Integer id = JsonPath.read(cree, "$.id");
        Integer question = JsonPath.read(cree, "$.questions[0].id");
        Integer suivi = JsonPath.read(creer("/api/suivis",
                "{\"patientId\": \"P-API\", \"acteId\": 950, \"protocoleId\": %d}".formatted(id)), "$.id");
        creer("/api/suivis/" + suivi + "/reponses", "{\"jour\": 1, \"questionId\": %d, \"valeur\": 2}".formatted(question));

        mvc.perform(avec(put("/api/protocoles/" + id), "dentiste").content(protocole("TEST_B", "[1, 3]", "Gonflement=5")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Douleur")));
        mvc.perform(avec(put("/api/protocoles/" + id), "dentiste").content(protocole("TEST_C", "[1, 3]", "Douleur=7")))
                .andExpect(status().isConflict());
        mvc.perform(avec(delete("/api/protocoles/" + id), "admin"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(avec(get("/api/protocoles/" + id), "dentiste")).andExpect(jsonPath("$.questions[0].libelle").value("Douleur"));
    }

    @Test
    void lesErreursNeMontrentPasLesTextesInternes() throws Exception {
        mvc.perform(avec(get("/api/protocoles/abc"), "dentiste"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Valeur invalide pour id : abc"))
                .andExpect(content().string(not(containsString("java.lang"))));
        mvc.perform(avec(patch("/api/protocoles/1"), "dentiste")).andExpect(status().isMethodNotAllowed());
        mvc.perform(avec(get("/api/inconnu"), "dentiste")).andExpect(status().isNotFound());
        mvc.perform(avec(post("/api/suivis/verifier-reponses?date=demain"), "dentiste")).andExpect(status().isBadRequest());
        mvc.perform(avec(post("/api/protocoles"), "dentiste").content("{\"acteCode\": ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("JSON")));
        mvc.perform(avec(post("/api/protocoles"), "dentiste").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requête invalide"))
                .andExpect(jsonPath("$.erreurs.acteCode").exists())
                .andExpect(jsonPath("$.erreurs.questions").exists())
                .andExpect(jsonPath("$.message").value(containsString("acteCode : "))); // champ lu par le front-end
        mvc.perform(avec(delete("/api/protocoles/1"), "dentiste")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Accès refusé"));
    }

    /** Une erreur imprévue : le détail va dans le journal, pas dans la réponse. */
    @Test
    void uneErreurImprevueResteGenerale() {
        var reponse = new tn.esprit.dentalcare.suivi.exception.GlobalExceptionHandler().erreurImprevue(
                new IllegalStateException("could not execute statement [select * from suivis]"),
                new org.springframework.web.context.request.ServletWebRequest(new org.springframework.mock.web.MockHttpServletRequest()));
        assertEquals(500, reponse.getStatusCode().value());
        assertTrue(!String.valueOf(reponse.getBody()).contains("select"), String.valueOf(reponse.getBody()));
    }

    @Test
    void leProtocoleDExtractionEstMarqueCommeExemple() throws Exception {
        String json = mvc.perform(avec(get("/api/protocoles"), "dentiste")).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<String> consignes = JsonPath.read(json, "$[?(@.acteCode == 'EXTRACTION')].consignes");
        assertEquals(1, consignes.size());
        assertTrue(consignes.get(0).startsWith("Exemple à valider par un praticien."), consignes.get(0));
    }

    @Test
    void swaggerAnnonceLesVraisCodes() throws Exception {
        String doc = mvc.perform(get("/api-docs")).andReturn().getResponse().getContentAsString();
        assertEquals(Set.of("200", "400", "401", "403", "404", "409"), codes(doc, "/api/protocoles/{id}", "put"));
        assertEquals(Set.of("204", "400", "401", "403", "404", "409"), codes(doc, "/api/protocoles/{id}", "delete"));
        assertEquals(Set.of("200", "400", "401", "403"), codes(doc, "/api/suivis/verifier-reponses", "post"));
        assertEquals(Set.of("200", "401", "403"), codes(doc, "/api/suivis", "get"));
        assertEquals(Set.of("201", "400", "401", "403", "404", "409"), codes(doc, "/api/suivis/{id}/reponses", "post"));
        assertEquals("#/components/schemas/ProblemDetail", JsonPath.read(doc,
                "$.paths['/api/suivis/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']"));
        assertEquals("patient-ahmed", JsonPath.read(doc, "$.components.schemas.SuiviRequest.properties.patientId.example"));
    }

    private static Set<String> codes(String doc, String chemin, String methode) {
        Map<String, Object> reponses = JsonPath.read(doc, "$.paths['" + chemin + "']." + methode + ".responses");
        return new TreeSet<>(reponses.keySet());
    }
}
