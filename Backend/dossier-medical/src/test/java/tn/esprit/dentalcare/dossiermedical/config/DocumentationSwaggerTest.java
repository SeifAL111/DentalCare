package tn.esprit.dentalcare.dossiermedical.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Swagger annonce les codes que le service renvoie vraiment, et chaque champ a un exemple. */
@SpringBootTest(properties = "eureka.client.enabled=false")
class DocumentationSwaggerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"allergies", "antecedents", "consentements", "partages", "journal-acces", "facteurs-risque"})
    void uneListeDUnDossierInconnuRepond404EtUnMauvaisIdentifiant400(String liste) throws Exception {
        mvc.perform(get("/api/dossiers/999999/" + liste)).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get("/api/dossiers/abc/" + liste)).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void lesParametresInvalidesRepondent400() throws Exception {
        mvc.perform(get("/api/dossiers?page=un")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/dossiers/patient/patient-ahmed/facteurs-risque?acte=INCONNU")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/dossiers/partages/inconnu")).andExpect(status().isBadRequest()); // praticienId manquant
    }

    @Test
    void chaqueOperationEtChaqueChampSontDocumentes() throws Exception {
        String doc = mvc.perform(get("/api-docs")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Map<String, Map<String, Map<String, Object>>> chemins = JsonPath.read(doc, "$.paths");
        int operations = 0;
        for (Map.Entry<String, Map<String, Map<String, Object>>> chemin : chemins.entrySet()) {
            for (Map<String, Object> operation : chemin.getValue().values()) {
                operations++;
                Set<?> codes = ((Map<?, ?>) operation.get("responses")).keySet();
                assertTrue(codes.containsAll(Set.of("401", "403")), chemin.getKey());
                if (chemin.getKey().matches(".*\\{(id|dossierId)}.*")) {
                    assertTrue(codes.containsAll(Set.of("400", "404")), chemin.getKey() + " " + codes);
                }
            }
        }
        assertEquals(33, operations);
        Map<String, Map<String, Object>> schemas = JsonPath.read(doc, "$.components.schemas");
        schemas.forEach((nom, schema) -> {
            Map<String, Map<String, Object>> champs = JsonPath.read(schema, "$.properties");
            champs.forEach((champ, s) -> assertTrue(s.containsKey("example") || contientUnAutreObjet(s), nom + "." + champ));
        });
        assertEquals("#/components/schemas/ProblemDetail", JsonPath.read(doc,
                "$.paths['/api/dossiers/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']"));
    }

    /** Un objet, une liste d'objets ou les champs du format d'erreur : leurs propres champs ont les exemples. */
    private static boolean contientUnAutreObjet(Map<String, Object> champ) {
        return champ.toString().contains("$ref") || champ.containsKey("additionalProperties");
    }
}
