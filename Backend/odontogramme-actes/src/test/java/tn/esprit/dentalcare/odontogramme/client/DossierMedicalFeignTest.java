package tn.esprit.dentalcare.odontogramme.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import feign.FeignException;
import feign.Request;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.odontogramme.service.BusinessRuleException;
import tn.esprit.dentalcare.odontogramme.service.ServiceIndisponibleException;

/** Le disjoncteur s'ouvre sur les pannes, jamais sur un 404 (patient sans dossier = acte refusé). */
@SpringBootTest(properties = "dentalcare.feign.enabled=true")
class DossierMedicalFeignTest {

    private static final Request REQUETE = Request.create(Request.HttpMethod.GET, "/api/dossiers", Map.of(),
            null, StandardCharsets.UTF_8, null);

    @MockitoBean
    private DossierMedicalClient client;

    @Autowired
    private DossierMedicalFeign dossier;

    @Test
    void un404RefuseToujoursEtUnePanneOuvreLeCircuit() {
        clearInvocations(client); // appels des données de démo au démarrage
        doThrow(new FeignException.NotFound("absent", REQUETE, null, null))
                .when(client).consentement(anyString(), anyString());
        for (int i = 0; i < 10; i++) {
            assertThrows(BusinessRuleException.class, () -> dossier.verifierConsentement("inconnu", "EXTRACTION"));
        }
        verify(client, times(10)).consentement(anyString(), anyString());

        clearInvocations(client);
        doThrow(new FeignException.ServiceUnavailable("panne", REQUETE, null, null))
                .when(client).consentement(anyString(), anyString());
        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> dossier.verifierConsentement("patient-ahmed", "EXTRACTION"));
        }
        // 3 échecs ouvrent le circuit : les 7 appels suivants ne partent plus sur le réseau
        verify(client, times(3)).consentement(anyString(), anyString());
    }

    /** Un token refusé n'est pas une panne : sans réponse sur le consentement, l'acte n'est pas enregistré. */
    @Test
    void unTokenRefuseParLeDossierBloqueLActe() {
        doThrow(new FeignException.Unauthorized("token refusé", REQUETE, null, null))
                .when(client).consentement(anyString(), anyString());
        assertThrows(ServiceIndisponibleException.class,
                () -> dossier.verifierConsentement("patient-ahmed", "EXTRACTION"));
    }

    @Test
    @DirtiesContext // le circuit ouvert ici ne doit pas gêner l'autre test
    void uneErreur500RefuseLaPrescriptionCarLesAllergiesSontInconnues() {
        doThrow(new FeignException.InternalServerError("panne", REQUETE, null, null))
                .when(client).contreIndication(anyString(), any());
        assertThrows(ServiceIndisponibleException.class,
                () -> dossier.verifierMedicament("patient-ahmed", "Amoxicilline 1 g"));
    }
}
