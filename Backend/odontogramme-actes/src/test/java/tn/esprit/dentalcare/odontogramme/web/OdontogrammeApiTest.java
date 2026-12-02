package tn.esprit.dentalcare.odontogramme.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP tests of the whole service (controllers + services + H2 database + seed data).
 * Each test uses its own patient id so the tests do not depend on each other.
 */
@SpringBootTest
class OdontogrammeApiTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    // ---------- Seed data and odontogram (rules 3 and 4) ----------

    @Test
    void donneesDemoEtatActuel() throws Exception {
        mvc.perform(get("/api/odontogrammes/patient-ahmed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dents", hasSize(32)))
                .andExpect(jsonPath("$.dents[?(@.dent == 46)].etat", contains("OBTUREE")))
                .andExpect(jsonPath("$.dents[?(@.dent == 48)].etat", contains("ABSENTE")))
                .andExpect(jsonPath("$.dents[?(@.dent == 36)].etat", contains("SAINE")))
                .andExpect(jsonPath("$.resume.SAINE").value(30));
    }

    @Test
    void etatAUneDatePassee() throws Exception {
        mvc.perform(get("/api/odontogrammes/patient-ahmed").param("date", "2026-09-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dents[?(@.dent == 46)].etat", contains("SAINE")));
        mvc.perform(get("/api/odontogrammes/patient-ahmed").param("date", "2026-09-15"))
                .andExpect(jsonPath("$.dents[?(@.dent == 46)].etat", contains("CARIEE")));
        mvc.perform(get("/api/odontogrammes/patient-elodie-mercier").param("date", "2026-07-01"))
                .andExpect(jsonPath("$.dents[?(@.dent == 21)].etat", contains("ABSENTE")));
        mvc.perform(get("/api/odontogrammes/patient-elodie-mercier").param("date", "2026-10-01"))
                .andExpect(jsonPath("$.dents[?(@.dent == 21)].etat", contains("IMPLANT")));
    }

    @Test
    void patientSansEvenementADesDentsSaines() throws Exception {
        mvc.perform(get("/api/odontogrammes/patient-inconnu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resume.SAINE").value(32));
    }

    @Test
    void dateAuMauvaisFormatDonne400() throws Exception {
        mvc.perform(get("/api/odontogrammes/patient-ahmed").param("date", "hier"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs[0].champ").value("date"));
    }

    @Test
    void historiqueDUneDent() throws Exception {
        mvc.perform(get("/api/odontogrammes/patient-ahmed/dents/46/historique"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etatActuel").value("OBTUREE"))
                .andExpect(jsonPath("$.evenements", hasSize(2)))
                .andExpect(jsonPath("$.evenements[0].type").value("CARIE_DIAGNOSTIQUEE"))
                .andExpect(jsonPath("$.evenements[1].type").value("OBTURATION"));
    }

    @Test
    void historiqueDentNonFdiDonne400() throws Exception {
        mvc.perform(get("/api/odontogrammes/patient-ahmed/dents/19/historique"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs[0].champ").value("dent"));
    }

    // ---------- Acts ----------

    @Test
    void parcoursCouronneSurLa36() throws Exception {
        String patient = "patient-parcours";
        creerActe(patient, 36, "DEVITALISATION").andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.evenement.type").value("DEVITALISATION"))
                .andExpect(jsonPath("$.evenement.etatResultant").value("OBTUREE"));
        creerActe(patient, 36, "EMPREINTE").andExpect(status().isCreated())
                .andExpect(jsonPath("$.evenement.etatResultant").value("OBTUREE"));
        creerActe(patient, 36, "POSE_COURONNE").andExpect(status().isCreated())
                .andExpect(jsonPath("$.evenement.etatResultant").value("COURONNE"));

        mvc.perform(get("/api/odontogrammes/" + patient + "/dents/36/historique"))
                .andExpect(jsonPath("$.etatActuel").value("COURONNE"))
                .andExpect(jsonPath("$.evenements", hasSize(3)));
        mvc.perform(get("/api/actes").param("patientId", patient))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].typeActe").value("POSE_COURONNE"));
    }

    @Test
    void lireUnActe() throws Exception {
        String body = creerActe("patient-lecture", 11, "DIAGNOSTIC_CARIE")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(body, "$.id");

        mvc.perform(get("/api/actes/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.typeActe").value("DIAGNOSTIC_CARIE"))
                .andExpect(jsonPath("$.evenement.acteId").value(id))
                .andExpect(jsonPath("$.evenement.etatResultant").value("CARIEE"));
    }

    @Test
    void acteIntrouvableDonne404() throws Exception {
        mvc.perform(get("/api/actes/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/actes/999999"));
    }

    @Test
    void numeroFdiInvalideDonne400() throws Exception {
        creerActe("patient-fdi", 19, "SOIN_CARIE")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs[0].champ").value("dent"))
                .andExpect(jsonPath("$.message", containsString("FDI")));
    }

    @Test
    void champsManquantsDonnent400AvecLaListe() throws Exception {
        mvc.perform(post("/api/actes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs", hasSize(4)))
                .andExpect(jsonPath("$.erreurs[*].champ", hasItem("typeActe")));
    }

    @Test
    void typeActeInconnuDonne400() throws Exception {
        mvc.perform(post("/api/actes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"patientId":"p","dentisteId":"d","dent":11,"typeActe":"PLOMBAGE"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dateFutureDonne400() throws Exception {
        mvc.perform(post("/api/actes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"patientId":"p","dentisteId":"d","dent":11,"typeActe":"DETARTRAGE","date":"2999-01-01T10:00:00"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs[0].champ").value("date"));
    }

    @Test
    void soinSurDentAbsenteDonne409() throws Exception {
        String patient = "patient-409-a";
        creerActe(patient, 26, "EXTRACTION").andExpect(status().isCreated());
        creerActe(patient, 26, "SOIN_CARIE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("ABSENTE")));
    }

    @Test
    void doubleExtractionDonne409() throws Exception {
        String patient = "patient-409-b";
        creerActe(patient, 17, "EXTRACTION").andExpect(status().isCreated());
        creerActe(patient, 17, "EXTRACTION").andExpect(status().isConflict());
    }

    @Test
    void implantSurDentPresenteDonne409() throws Exception {
        creerActe("patient-409-c", 14, "IMPLANT")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("absente")));
    }

    @Test
    void acteRefuseNeLaissePasDeTrace() throws Exception {
        String patient = "patient-409-d";
        creerActe(patient, 33, "IMPLANT").andExpect(status().isConflict());
        mvc.perform(get("/api/actes").param("patientId", patient)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/odontogrammes/" + patient + "/dents/33/historique"))
                .andExpect(jsonPath("$.evenements", hasSize(0)));
    }

    @Test
    void acteAnterieurAuDernierEvenementDonne409() throws Exception {
        // the seed data has an event on 46 on 2026-09-24: an act dated before is refused
        mvc.perform(post("/api/actes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"patientId":"patient-ahmed","dentisteId":"praticien-moreau","dent":46,
                         "typeActe":"DETARTRAGE","date":"2026-09-01T10:00:00"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("antérieure")));
    }

    @Test
    void listeSansPatientIdDonne400() throws Exception {
        mvc.perform(get("/api/actes"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs[0].champ").value("patientId"));
    }

    @Test
    void pasDeModificationNiDeSuppression() throws Exception {
        mvc.perform(put("/api/actes/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.message", containsString("ajout seul")));
        mvc.perform(delete("/api/actes/1")).andExpect(status().isMethodNotAllowed());
    }

    // ---------- Correction (a new event, the old ones stay) ----------

    @Test
    void correctionAjouteUnEvenement() throws Exception {
        String patient = "patient-correction";
        creerActe(patient, 47, "DIAGNOSTIC_CARIE").andExpect(status().isCreated());

        String correction = """
                {"etatCorrige":"SAINE","dentisteId":"praticien-moreau","motif":"Carie saisie sur la mauvaise dent"}""";
        mvc.perform(post("/api/odontogrammes/" + patient + "/dents/47/corrections")
                        .contentType(MediaType.APPLICATION_JSON).content(correction))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("CORRECTION"))
                .andExpect(jsonPath("$.etatResultant").value("SAINE"));

        mvc.perform(get("/api/odontogrammes/" + patient + "/dents/47/historique"))
                .andExpect(jsonPath("$.etatActuel").value("SAINE"))
                .andExpect(jsonPath("$.evenements", hasSize(2)))
                .andExpect(jsonPath("$.evenements[0].type").value("CARIE_DIAGNOSTIQUEE"));

        // correcting to the state the tooth already has changes nothing: 409
        mvc.perform(post("/api/odontogrammes/" + patient + "/dents/47/corrections")
                        .contentType(MediaType.APPLICATION_JSON).content(correction))
                .andExpect(status().isConflict());
    }

    // ---------- Prescriptions ----------

    @Test
    void creerEtLireUneOrdonnance() throws Exception {
        String body = mvc.perform(post("/api/ordonnances").contentType(MediaType.APPLICATION_JSON).content("""
                        {"patientId":"patient-ordo","dentisteId":"praticien-moreau",
                         "lignes":[{"medicament":"Ibuprofène 400 mg","posologie":"1 comprimé 3 fois par jour","duree":"5 jours"}]}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lignes", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(body, "$.id");

        mvc.perform(get("/api/ordonnances/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].medicament").value("Ibuprofène 400 mg"));
        mvc.perform(get("/api/ordonnances").param("patientId", "patient-ordo"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/ordonnances").param("patientId", "patient-ahmed"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].lignes", hasSize(2)));
    }

    @Test
    void ordonnanceSansLigneDonne400() throws Exception {
        mvc.perform(post("/api/ordonnances").contentType(MediaType.APPLICATION_JSON).content("""
                        {"patientId":"p","dentisteId":"d","lignes":[]}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs[0].champ").value("lignes"));
    }

    @Test
    void ligneIncompleteDonne400() throws Exception {
        mvc.perform(post("/api/ordonnances").contentType(MediaType.APPLICATION_JSON).content("""
                        {"patientId":"p","dentisteId":"d","lignes":[{"medicament":"Ibuprofène"}]}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs", hasSize(2)));
    }

    @Test
    void ordonnanceIntrouvableDonne404() throws Exception {
        mvc.perform(get("/api/ordonnances/999999")).andExpect(status().isNotFound());
    }

    private ResultActions creerActe(String patientId, int dent, String typeActe) throws Exception {
        return mvc.perform(post("/api/actes").contentType(MediaType.APPLICATION_JSON).content("""
                {"patientId":"%s","dentisteId":"praticien-moreau","dent":%d,"typeActe":"%s","etapePlanId":3}"""
                .formatted(patientId, dent, typeActe)));
    }
}
