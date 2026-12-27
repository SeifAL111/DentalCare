package tn.esprit.dentalcare.odontogramme.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** De vraies requêtes HTTP vers un faux dossier-medical et un faux Keycloak : quel token part avec l'appel ? */
@SpringBootTest(properties = {"dentalcare.feign.enabled=true", "eureka.client.enabled=false"})
@DirtiesContext
class JetonFeignTest {

    private static final List<String> jetons = new CopyOnWriteArrayList<>();
    private static final HttpServer serveur = demarrer();

    @Autowired
    private DossierMedicalPort dossier;

    private static HttpServer demarrer() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.createContext("/api", echange -> {
                jetons.add(String.valueOf(echange.getRequestHeaders().getFirst("Authorization")));
                repondre(echange, "{\"autorise\":true}");
            });
            s.createContext("/token", echange -> repondre(echange,
                    "{\"access_token\":\"jeton-du-service\",\"token_type\":\"Bearer\",\"expires_in\":300}"));
            s.start();
            return s;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void repondre(HttpExchange echange, String json) throws IOException {
        byte[] octets = json.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Content-Type", "application/json");
        echange.sendResponseHeaders(200, octets.length);
        echange.getResponseBody().write(octets);
        echange.close();
    }

    @DynamicPropertySource
    static void adresses(DynamicPropertyRegistry registre) {
        String url = "http://localhost:" + serveur.getAddress().getPort();
        registre.add("spring.cloud.openfeign.client.config.dossier-medical.url", () -> url);
        registre.add("spring.security.oauth2.client.provider.keycloak.token-uri", () -> url + "/token");
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
        jetons.clear();
    }

    @AfterAll
    static void arreter() {
        serveur.stop(0);
    }

    /** Le disjoncteur change de thread : le token de l'utilisateur doit suivre quand même. */
    @Test
    void leTokenDeLUtilisateurEstTransmis() {
        jetons.clear();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                Jwt.withTokenValue("jeton-de-ahmed").header("alg", "RS256").subject("ahmed").build()));
        dossier.verifierConsentement("patient-ahmed", "DEVITALISATION");
        assertEquals(List.of("Bearer jeton-de-ahmed"), jetons);
    }

    /** Cas d'un message RabbitMQ ou d'une tâche planifiée : personne n'est connecté. */
    @Test
    void sansUtilisateurLeCompteDeServiceEstUtilise() {
        jetons.clear();
        dossier.verifierConsentement("patient-ahmed", "DEVITALISATION");
        assertEquals(List.of("Bearer jeton-du-service"), jetons);
    }
}
