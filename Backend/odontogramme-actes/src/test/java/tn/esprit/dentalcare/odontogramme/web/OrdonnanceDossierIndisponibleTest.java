package tn.esprit.dentalcare.odontogramme.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Dossier Médical est réellement injoignable ici : Feign est actif, mais aucune instance n'existe. */
@SpringBootTest(properties = {
        "dentalcare.feign.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:dossier_indisponible;DB_CLOSE_DELAY=-1;MODE=MySQL"})
class OrdonnanceDossierIndisponibleTest {

    @Autowired
    private WebApplicationContext context;

    @Test
    void chaquePrescriptionEstRefuseeEtRienNEstEnregistre() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        // Les premiers appels échouent, puis le circuit est ouvert : la réponse reste la même
        for (int i = 0; i < 6; i++) {
            mvc.perform(post("/api/ordonnances").contentType(MediaType.APPLICATION_JSON).content("""
                            {"patientId":"patient-test","dentisteId":"praticien-moreau",
                             "lignes":[{"medicament":"Paracétamol 1 g","posologie":"3 par jour","duree":"3 jours"}]}"""))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.message", containsString("dossier-medical est indisponible")));
        }
        mvc.perform(get("/api/ordonnances").param("patientId", "patient-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void leServiceDemarreAvecSonOrdonnanceDeDemo() throws Exception {
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/api/ordonnances").param("patientId", "patient-ahmed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }
}
