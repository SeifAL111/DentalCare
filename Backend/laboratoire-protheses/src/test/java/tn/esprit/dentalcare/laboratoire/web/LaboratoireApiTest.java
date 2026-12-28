package tn.esprit.dentalcare.laboratoire.web;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Les réponses de l'API : mêmes noms JSON qu'avant, erreurs au format Problem Details, codes annoncés dans Swagger. */
@SpringBootTest
@DirtiesContext
class LaboratoireApiTest {

    private static final String LABO = "{\"nom\": \"Labo Test\", \"telephone\": \"71 000 111\", \"email\": \"labo@example.com\"}";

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

    private Integer creer(String chemin, String json) throws Exception {
        return JsonPath.read(mvc.perform(avec(post(chemin), "dentiste").content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Test
    void creerModifierPuisSupprimerUnLaboratoire() throws Exception {
        Integer id = creer("/api/laboratoires", LABO);
        mvc.perform(avec(patch("/api/laboratoires/" + id + "/suspendre"), "dentiste")).andExpect(status().isOk());

        mvc.perform(avec(put("/api/laboratoires/" + id), "dentiste").content("{\"nom\": \"Labo Tunis\", \"adresse\": \"Tunis\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Labo Tunis"))
                .andExpect(jsonPath("$.adresse").value("Tunis"))
                .andExpect(jsonPath("$.suspendu").value(true)) // une modification ne remet pas en service
                .andExpect(jsonPath("$.statut").value("SUSPENDU"));

        mvc.perform(avec(delete("/api/laboratoires/" + id), "dentiste")).andExpect(status().isForbidden());
        mvc.perform(avec(delete("/api/laboratoires/" + id), "admin")).andExpect(status().isNoContent());
        mvc.perform(avec(get("/api/laboratoires/" + id), "dentiste")).andExpect(status().isNotFound());
    }

    @Test
    void unLaboratoireQuiADesCommandesNeSeSupprimePas() throws Exception {
        Integer labo = creer("/api/laboratoires", LABO);
        creer("/api/protheses?laboratoireId=" + labo, "{\"patientId\": \"patient-test\", \"typeProthese\": \"Couronne\"}");

        mvc.perform(avec(delete("/api/laboratoires/" + labo), "admin"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflit"))
                .andExpect(jsonPath("$.detail").value(containsString("suspendu")));
        mvc.perform(avec(get("/api/laboratoires/" + labo), "dentiste")).andExpect(status().isOk());
    }

    /** Le front-end lit ces noms : ils sont les mêmes que ceux des entités d'avant. */
    @Test
    void lesNomsJsonNeChangentPas() throws Exception {
        Integer labo = creer("/api/laboratoires", LABO);
        Integer id = creer("/api/protheses?laboratoireId=" + labo,
                "{\"patientId\": \"patient-test\", \"planId\": 1, \"etapePlanId\": 2, \"dent\": 36, \"typeProthese\": \"Couronne\", \"datePromesse\": \"2030-01-15\"}");
        String json = mvc.perform(avec(get("/api/protheses/" + id), "dentiste")).andReturn().getResponse().getContentAsString();
        assertEquals(new TreeSet<>(Set.of("id", "patientId", "planId", "etapePlanId", "dent", "typeProthese", "statut",
                "dateDemande", "datePromesse", "retardSignaleLe", "laboratoire")), new TreeSet<>(JsonPath.<Map<String, Object>>read(json, "$").keySet()));
        assertEquals(new TreeSet<>(Set.of("id", "nom", "adresse", "telephone", "email", "suspendu", "statut")),
                new TreeSet<>(JsonPath.<Map<String, Object>>read(json, "$.laboratoire").keySet()));

        for (String statut : List.of("ACCEPTEE", "EN_FABRICATION", "CONTROLE")) {
            mvc.perform(avec(patch("/api/protheses/" + id + "/statut?statut=" + statut), "dentiste"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value(statut));
        }
        mvc.perform(avec(post("/api/protheses/" + id + "/retouches?motif=Teinte"), "dentiste")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.commandeProthese.statut").value("RETOUCHE"));
        mvc.perform(avec(get("/api/protheses/" + id + "/retouches"), "dentiste")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motif").value("Teinte"));
    }

    @Test
    void champsInvalides400() throws Exception {
        mvc.perform(avec(post("/api/laboratoires"), "dentiste").content("{\"nom\": \" \", \"email\": \"pas-un-email\", \"telephone\": \"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Requête invalide"))
                .andExpect(jsonPath("$.erreurs.nom").exists())
                .andExpect(jsonPath("$.erreurs.email").exists())
                .andExpect(jsonPath("$.erreurs.telephone").exists())
                .andExpect(jsonPath("$.erreur").value(containsString("nom : "))); // champ lu par les anciens clients
        mvc.perform(avec(post("/api/protheses?laboratoireId=1"), "dentiste").content("{\"dent\": 99}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.patientId").exists())
                .andExpect(jsonPath("$.erreurs.typeProthese").exists())
                .andExpect(jsonPath("$.erreurs.dent").exists());
        mvc.perform(avec(post("/api/protheses/1/retouches?motif="), "dentiste")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("motif")));
        mvc.perform(avec(post("/api/protheses"), "dentiste").content("{\"patientId\": \"p\", \"typeProthese\": \"Couronne\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Paramètre obligatoire manquant : laboratoireId"));
        mvc.perform(avec(patch("/api/protheses/1/statut?statut=FINI"), "dentiste")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valeur invalide pour statut : FINI"));
        mvc.perform(avec(post("/api/laboratoires"), "dentiste").content("{\"nom\": ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("JSON")));
    }

    @Test
    void introuvable404EtTransitionInterdite409() throws Exception {
        for (String chemin : List.of("/api/laboratoires/999999", "/api/laboratoires/999999/commandes",
                "/api/protheses/999999", "/api/protheses/999999/retouches")) {
            mvc.perform(avec(get(chemin), "dentiste"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.title").value("Ressource introuvable"));
        }
        Integer labo = creer("/api/laboratoires", LABO);
        Integer id = creer("/api/protheses?laboratoireId=" + labo, "{\"patientId\": \"patient-test\", \"typeProthese\": \"Couronne\"}");
        mvc.perform(avec(patch("/api/protheses/" + id + "/statut?statut=PRETE"), "dentiste"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Transition interdite de EN_ATTENTE vers PRETE"));
        mvc.perform(avec(patch("/api/laboratoires/" + labo + "/suspendre"), "dentiste")).andExpect(status().isOk());
        mvc.perform(avec(post("/api/protheses?laboratoireId=" + labo), "dentiste").content("{\"patientId\": \"p\", \"typeProthese\": \"Couronne\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void swaggerAnnonceLesVraisCodes() throws Exception {
        String doc = mvc.perform(get("/api-docs")).andReturn().getResponse().getContentAsString();
        assertEquals(Set.of("201", "400", "401", "403"), codes(doc, "/api/laboratoires", "post"));
        assertEquals(Set.of("200", "400", "401", "403", "404"), codes(doc, "/api/laboratoires/{id}", "put"));
        assertEquals(Set.of("204", "400", "401", "403", "404", "409"), codes(doc, "/api/laboratoires/{id}", "delete"));
        assertEquals(Set.of("201", "400", "401", "403", "404", "409"), codes(doc, "/api/protheses", "post"));
        assertEquals(Set.of("200", "400", "401", "403", "404", "409"), codes(doc, "/api/protheses/{id}/statut", "patch"));
        // aucune opération sans résumé, ni sans les 401 et 403 communes
        Map<String, Map<String, Map<String, Object>>> chemins = JsonPath.read(doc, "$.paths");
        int operations = 0;
        for (Map<String, Map<String, Object>> methodes : chemins.values()) {
            for (Map<String, Object> operation : methodes.values()) {
                operations++;
                assertTrue(operation.containsKey("summary"), operation.toString());
                assertTrue(((Map<?, ?>) operation.get("responses")).keySet().containsAll(Set.of("401", "403")), operation.toString());
            }
        }
        assertEquals(15, operations);
        assertEquals("#/components/schemas/ProblemDetail", JsonPath.read(doc,
                "$.paths['/api/protheses/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']"));
        assertEquals("patient-ahmed", JsonPath.read(doc, "$.components.schemas.CommandeRequest.properties.patientId.example"));
        assertEquals("bearer", JsonPath.read(doc, "$.components.securitySchemes.keycloak.scheme"));
    }

    private static Set<String> codes(String doc, String chemin, String methode) {
        Map<String, Object> reponses = JsonPath.read(doc, "$.paths['" + chemin + "']." + methode + ".responses");
        return new TreeSet<>(reponses.keySet());
    }
}
