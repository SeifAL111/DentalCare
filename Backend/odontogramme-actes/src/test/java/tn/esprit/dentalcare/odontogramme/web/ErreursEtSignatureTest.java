package tn.esprit.dentalcare.odontogramme.web;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** Erreurs au format Problem Details, codes de Swagger, et un dentiste qui signe toujours avec son propre nom. */
@SpringBootTest(properties = "eureka.client.enabled=false")
class ErreursEtSignatureTest {

    private static final String ORDONNANCE = """
            {"patientId": "patient-signature", "dentisteId": "un-autre-dentiste",
             "lignes": [{"medicament": "Paracétamol 1 g", "posologie": "1 comprimé 3 fois par jour", "duree": "5 jours"}]}""";

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private JwtDecoder decodeur;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        for (String role : List.of("dentiste", "admin")) {
            doReturn(Jwt.withTokenValue("jeton").header("alg", "RS256").subject("test")
                    .claim("preferred_username", "compte-" + role)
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

    @Test
    void unDentisteSigneAvecSonCompte() throws Exception {
        mvc.perform(avec(post("/api/ordonnances"), "dentiste").content(ORDONNANCE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dentisteId").value("compte-dentiste"));
        mvc.perform(avec(post("/api/actes"), "dentiste").content(
                        "{\"patientId\": \"patient-signature\", \"dentisteId\": \"un-autre-dentiste\", \"dent\": 14, \"typeActe\": \"DIAGNOSTIC_CARIE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dentisteId").value("compte-dentiste"));
        mvc.perform(avec(post("/api/odontogrammes/patient-signature/dents/15/corrections"), "dentiste").content(
                        "{\"etatCorrige\": \"CARIEE\", \"dentisteId\": \"un-autre-dentiste\", \"motif\": \"Erreur de saisie\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentaire").value(containsString("Correction par compte-dentiste")));
        // l'admin n'est pas dentiste : il saisit pour le dentiste nommé dans la requête
        mvc.perform(avec(post("/api/ordonnances"), "admin").content(ORDONNANCE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dentisteId").value("un-autre-dentiste"));
    }

    @Test
    void lesErreursSontAuFormatProblemDetails() throws Exception {
        mvc.perform(avec(get("/api/actes/999999"), "dentiste"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Ressource introuvable"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.instance").value("/api/actes/999999"))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.message").exists()); // champ lu par le front-end
        mvc.perform(avec(post("/api/actes"), "dentiste").content("{\"dent\": 19}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requête invalide"))
                .andExpect(jsonPath("$.erreurs[0].champ").exists());
        // L'historique est en ajout seul : on ne supprime pas un acte
        mvc.perform(avec(delete("/api/actes/1"), "admin"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString("ajout seul")));
        mvc.perform(avec(post("/api/actes"), "dentiste").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void swaggerAnnonceLesVraisCodes() throws Exception {
        String doc = mvc.perform(get("/api-docs")).andReturn().getResponse().getContentAsString();
        assertEquals(Set.of("200", "401", "403"), codes(doc, "/api/actes/recents", "get"));
        assertEquals(Set.of("201", "400", "401", "403", "409", "503"), codes(doc, "/api/actes", "post"));
        assertEquals(Set.of("200", "400", "401", "403", "404"), codes(doc, "/api/ordonnances/{id}", "get"));
        Map<String, Map<String, Map<String, Object>>> chemins = JsonPath.read(doc, "$.paths");
        chemins.forEach((chemin, methodes) -> {
            assertTrue(Set.of("get", "post").containsAll(methodes.keySet()), chemin); // ni PUT ni DELETE
            methodes.values().forEach(o -> assertTrue(((Map<?, ?>) o.get("responses")).keySet().containsAll(Set.of("401", "403")), chemin));
        });
        assertEquals("#/components/schemas/ProblemDetail", JsonPath.read(doc,
                "$.paths['/api/actes/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']"));
    }

    private static Set<String> codes(String doc, String chemin, String methode) {
        Map<String, Object> reponses = JsonPath.read(doc, "$.paths['" + chemin + "']." + methode + ".responses");
        return new TreeSet<>(reponses.keySet());
    }
}
