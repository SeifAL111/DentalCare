package tn.esprit.dentalcare.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Accès sans token. 503 = la sécurité laisse passer, mais aucun microservice ne tourne pendant le test. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
class SecurityRulesTest {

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
}
