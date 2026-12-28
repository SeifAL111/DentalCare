package tn.esprit.dentalcare.agendaclinique.web;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

/** Fauteuils et disponibilités par l'API, erreurs au format Problem Details, codes annoncés dans Swagger. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "agenda.offres.verification-ms=3600000"})
class AgendaApiTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private JwtDecoder decodeur;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        for (String role : List.of("admin", "assistant")) {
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
        return JsonPath.read(mvc.perform(avec(post(chemin), "assistant").content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String fauteuil(String numero, String salle) {
        return "{\"numero\": \"%s\", \"salle\": \"%s\"}".formatted(numero, salle);
    }

    private static String plage(String jour, String debut, String fin) {
        return "{\"praticienId\": \"PRAT-API\", \"jour\": \"%s\", \"debut\": \"%s\", \"fin\": \"%s\"}".formatted(jour, debut, fin);
    }

    @Test
    void modifierPuisSupprimerUnFauteuil() throws Exception {
        Integer id = creer("/api/fauteuils", fauteuil("API-1", "Salle A"));
        creer("/api/fauteuils", fauteuil("API-2", "Salle B"));

        mvc.perform(avec(put("/api/fauteuils/" + id), "assistant").content(fauteuil("API-1", "Salle C")))
                .andExpect(status().isOk()) // garder son propre numéro n'est pas un doublon
                .andExpect(jsonPath("$.salle").value("Salle C"));
        mvc.perform(avec(put("/api/fauteuils/" + id), "assistant").content(fauteuil("API-2", "Salle C")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Un fauteuil porte déjà le numéro API-2"));

        mvc.perform(avec(delete("/api/fauteuils/" + id), "assistant")).andExpect(status().isForbidden());
        mvc.perform(avec(delete("/api/fauteuils/" + id), "admin")).andExpect(status().isNoContent());
        mvc.perform(avec(get("/api/fauteuils/" + id), "assistant")).andExpect(status().isNotFound());
    }

    @Test
    void unFauteuilQuiADesRendezVousNeSeSupprimePas() throws Exception {
        Integer id = creer("/api/fauteuils", fauteuil("API-3", "Salle A"));
        LocalDate lundi = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(30);
        creer("/api/rdv", "{\"patientId\": \"PAT-API\", \"praticienId\": \"PRAT-001\", \"fauteuilId\": %d, \"acteCode\": \"DEVIT\", \"debut\": \"%sT09:00:00\"}"
                .formatted(id, lundi));

        mvc.perform(avec(delete("/api/fauteuils/" + id), "admin"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflit"))
                .andExpect(jsonPath("$.detail").value(containsString("hors service")));
        mvc.perform(avec(get("/api/fauteuils/" + id), "assistant")).andExpect(status().isOk());
    }

    @Test
    void lireEtModifierUneDisponibilite() throws Exception {
        Integer matin = creer("/api/disponibilites", plage("FRIDAY", "08:00", "12:00"));
        creer("/api/disponibilites", plage("FRIDAY", "14:00", "18:00"));

        mvc.perform(avec(get("/api/disponibilites/" + matin), "assistant")).andExpect(status().isOk())
                .andExpect(jsonPath("$.debut").value("08:00:00"));
        // elle ne se chevauche pas elle-même...
        mvc.perform(avec(put("/api/disponibilites/" + matin), "assistant").content(plage("FRIDAY", "09:00", "13:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.debut").value("09:00:00"));
        // ... mais elle ne peut pas chevaucher l'après-midi, ni finir avant de commencer
        mvc.perform(avec(put("/api/disponibilites/" + matin), "assistant").content(plage("FRIDAY", "09:00", "15:00")))
                .andExpect(status().isConflict());
        mvc.perform(avec(put("/api/disponibilites/" + matin), "assistant").content(plage("FRIDAY", "13:00", "09:00")))
                .andExpect(status().isBadRequest());
        mvc.perform(avec(get("/api/disponibilites/" + matin), "assistant"))
                .andExpect(jsonPath("$.fin").value("13:00:00")); // les refus n'ont rien changé
        mvc.perform(avec(get("/api/disponibilites/999999"), "assistant")).andExpect(status().isNotFound());
        mvc.perform(avec(put("/api/disponibilites/999999"), "assistant").content(plage("FRIDAY", "09:00", "10:00")))
                .andExpect(status().isNotFound());
    }

    @Test
    void lesErreursSontAuFormatProblemDetails() throws Exception {
        mvc.perform(avec(post("/api/fauteuils"), "assistant").content("{\"numero\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Requête invalide"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erreurs.numero").exists())
                .andExpect(jsonPath("$.erreurs.salle").exists())
                .andExpect(jsonPath("$.message").value(containsString("numero : "))); // champ lu par le front-end
        mvc.perform(avec(get("/api/rdv/abc"), "assistant")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valeur invalide pour id : abc"));
        mvc.perform(avec(get("/api/rdv?date=demain"), "assistant")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valeur invalide pour date : demain"));
        mvc.perform(avec(get("/api/creneaux"), "assistant")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Paramètre obligatoire manquant : acte"));
        mvc.perform(avec(post("/api/disponibilites"), "assistant").content(plage("LUNDI", "09:00", "10:00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("JSON")));
        mvc.perform(avec(get("/api/rdv/999999"), "assistant")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Ressource introuvable"));
    }

    @Test
    void swaggerAnnonceLesVraisCodes() throws Exception {
        String doc = mvc.perform(get("/api-docs")).andReturn().getResponse().getContentAsString();
        assertEquals(Set.of("201", "400", "401", "403", "404", "409"), codes(doc, "/api/rdv", "post"));
        assertEquals(Set.of("200", "400", "401", "403", "404", "409", "410"), codes(doc, "/api/offres/{id}/accepter", "post"));
        assertEquals(Set.of("204", "400", "401", "403", "404", "409"), codes(doc, "/api/fauteuils/{id}", "delete"));
        assertEquals(Set.of("200", "400", "401", "403", "404", "409"), codes(doc, "/api/disponibilites/{id}", "put"));

        Map<String, Map<String, Map<String, Object>>> chemins = JsonPath.read(doc, "$.paths");
        int operations = 0;
        for (Map.Entry<String, Map<String, Map<String, Object>>> chemin : chemins.entrySet()) {
            for (Map<String, Object> operation : chemin.getValue().values()) {
                operations++;
                Set<?> codes = ((Map<?, ?>) operation.get("responses")).keySet();
                assertTrue(codes.containsAll(Set.of("401", "403")), chemin.getKey());
                if (chemin.getKey().contains("{id}")) {
                    assertTrue(codes.containsAll(Set.of("400", "404")), chemin.getKey());
                }
            }
        }
        assertEquals(29, operations);
        // chaque champ des requêtes et des réponses a un exemple
        Map<String, Map<String, Object>> schemas = JsonPath.read(doc, "$.components.schemas");
        schemas.forEach((nom, schema) -> {
            if (nom.endsWith("Request") || nom.endsWith("Response")) {
                Map<String, Map<String, Object>> champs = JsonPath.read(schema, "$.properties");
                champs.forEach((champ, s) -> assertTrue(s.containsKey("example"), nom + "." + champ));
            }
        });
        assertEquals("08:30", JsonPath.read(doc, "$.components.schemas.DisponibiliteRequest.properties.debut.example"));
        assertEquals("#/components/schemas/ProblemDetail", JsonPath.read(doc,
                "$.paths['/api/rdv/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']"));
    }

    private static Set<String> codes(String doc, String chemin, String methode) {
        Map<String, Object> reponses = JsonPath.read(doc, "$.paths['" + chemin + "']." + methode + ".responses");
        return new TreeSet<>(reponses.keySet());
    }
}
