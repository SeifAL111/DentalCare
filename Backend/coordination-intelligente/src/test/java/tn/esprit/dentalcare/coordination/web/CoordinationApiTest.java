package tn.esprit.dentalcare.coordination.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class CoordinationApiTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void creerPuisApprouverEcritLaudit() throws Exception {
        String body = """
                {"patientId":"patient-test","serviceCible":"AGENDA","titre":"Créneau test","description":"Poser une couronne"}
                """;

        String created = mvc.perform(post("/api/propositions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.id");

        mvc.perform(patch("/api/propositions/" + id + "/approuver"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("APPROUVEE"))
                .andExpect(jsonPath("$.decidePar").value("praticien-moreau"));

        mvc.perform(patch("/api/propositions/" + id + "/approuver"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.propositionId == " + id + " && @.action == 'PROPOSITION_APPROUVEE')]").exists());
    }

    @Test
    void propositionIncompleteEstRejetee() throws Exception {
        mvc.perform(post("/api/propositions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":\"patient-test\"}"))
                .andExpect(status().isBadRequest());
    }
}
