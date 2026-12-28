package tn.esprit.dentalcare.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Mono;

/** Accès sans token, puis avec chaque rôle. 503 = la sécurité laisse passer, mais aucun microservice ne tourne pendant le test. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
class SecurityRulesTest {

    /** Remplace Keycloak : le token contient seulement le nom du rôle. */
    @MockitoBean
    private ReactiveJwtDecoder decodeur;

    @LocalServerPort
    private int port;

    @ParameterizedTest
    @CsvSource({
        "GET,    /api/dossiers,                           401",
        "DELETE, /api/plans/1,                            401",
        "GET,    /docs/dossier-medical/api-docs,          503",
        "GET,    /docs/dossier-medical/api/dossiers,      401",
        "DELETE, /docs/plan-traitement/api/plans/1,       401",
        "GET,    /docs/plan-traitement/h2-console,        401",
        "GET,    /api/notifications,                      401",
        "GET,    /actuator/prometheus,                    401",
        "GET,    /docs/plan-traitement/actuator/prometheus, 401",
        "GET,    /actuator/health,                        200"
    })
    void sansToken(String methode, String chemin, int attendu) throws Exception {
        HttpRequest requete = HttpRequest.newBuilder(URI.create("http://localhost:" + port + chemin))
                .method(methode, HttpRequest.BodyPublishers.noBody())
                .build();
        assertEquals(attendu,
                HttpClient.newHttpClient().send(requete, HttpResponse.BodyHandlers.discarding()).statusCode());
    }

    /** Les 5 rôles de la conception. 503 = la Gateway laisse passer ; le service vérifie ensuite lui-même. */
    @ParameterizedTest
    @CsvSource({
        "user,        GET,    /api/dossiers,          503",
        "user,        DELETE, /api/plans/1,           403",
        "admin,       DELETE, /api/plans/1,           503",
        "dentiste,    GET,    /api/dossiers,          503",
        "dentiste,    DELETE, /api/plans/1,           403",
        "assistant,   POST,   /api/rdv,               503",
        "prothesiste, GET,    /api/protheses,         503",
        "prothesiste, GET,    /api/laboratoires,      503",
        "prothesiste, GET,    /api/dossiers,          403",
        "prothesiste, GET,    /api/plans,             403",
        "patient,     GET,    /api/rdv?patientId=x,   503",
        "patient,     GET,    /api/plans?patientId=x, 503",
        "patient,     GET,    /api/notifications,     503",
        "patient,     POST,   /api/rdv,               403",
        "patient,     GET,    /api/plans/1,           403",
        "patient,     PATCH,  /api/plans/1/accepter,  503",
        "patient,     PATCH,  /api/plans/1/proposer,  403",
        "patient,     PATCH,  /api/plans/1/abandonner, 403",
        "patient,     PATCH,  /api/plans/1/reserver-seances, 403",
        "patient,     DELETE, /api/plans/1,           403",
        "prothesiste, PATCH,  /api/plans/1/accepter,  403",
        "patient,     GET,    /api/protheses,         403",
        "patient,     GET,    /api/dossiers,          403",
        "aucun,       GET,    /api/dossiers,          503"
    })
    void avecUnRole(String role, String methode, String chemin, int attendu) throws Exception {
        when(decodeur.decode(role)).thenReturn(Mono.just(Jwt.withTokenValue(role).header("alg", "RS256").subject("test")
                .claim("resource_access", Map.of("dentalcare-gateway", Map.of("roles", List.of(role)))).build()));
        HttpRequest requete = HttpRequest.newBuilder(URI.create("http://localhost:" + port + chemin))
                .header("Authorization", "Bearer " + role)
                .method(methode, HttpRequest.BodyPublishers.noBody())
                .build();
        assertEquals(attendu,
                HttpClient.newHttpClient().send(requete, HttpResponse.BodyHandlers.discarding()).statusCode());
    }
}
