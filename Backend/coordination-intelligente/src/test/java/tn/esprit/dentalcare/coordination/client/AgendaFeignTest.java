package tn.esprit.dentalcare.coordination.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** De vraies requêtes HTTP vers un faux agenda : prouve que PATCH part bien et que 4xx et panne sont distingués. */
// Sans token ici : il a son propre test (JetonFeignTest)
@SpringBootTest(properties = {"dentalcare.feign.enabled=true", "dentalcare.security.enabled=false"})
@DirtiesContext
class AgendaFeignTest {

    private static final List<String> recues = new CopyOnWriteArrayList<>();
    private static final HttpServer serveur = demarrer();
    private static volatile int statut = 200;
    private static volatile String reponse = "[]";

    @Autowired
    private AgendaPort agenda;

    private static HttpServer demarrer() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.createContext("/", echange -> {
                String corps = new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                recues.add(echange.getRequestMethod() + " " + echange.getRequestURI() + " " + corps);
                byte[] octets = reponse.getBytes(StandardCharsets.UTF_8);
                echange.getResponseHeaders().add("Content-Type", "application/json");
                echange.sendResponseHeaders(statut, octets.length);
                echange.getResponseBody().write(octets);
                echange.close();
            });
            s.start();
            return s;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @DynamicPropertySource
    static void adresse(DynamicPropertyRegistry registre) {
        registre.add("spring.cloud.openfeign.client.config.agenda-clinique.url",
                () -> "http://localhost:" + serveur.getAddress().getPort());
    }

    @AfterAll
    static void arreter() {
        serveur.stop(0);
    }

    @BeforeEach
    void vider() {
        recues.clear();
        statut = 200;
    }

    @Test
    void leProchainRendezVousConfirmeDeLEtapeEstTrouve() {
        String debut = LocalDate.now().plusDays(3).atTime(9, 0) + ":00";
        reponse = """
                [{"id":1,"acteCode":"DEVIT","debut":"%1$s","praticienId":"PRAT-001","statut":"CONFIRME","etapePlanId":33},
                 {"id":2,"acteCode":"POSE_COURONNE","debut":"%1$s","praticienId":"PRAT-001","statut":"ANNULE","etapePlanId":34},
                 {"id":3,"acteCode":"POSE_COURONNE","debut":"%1$s","praticienId":"PRAT-001","statut":"CONFIRME","etapePlanId":34}]
                """.formatted(debut);

        assertEquals(3L, agenda.rendezVousDeLEtape("patient-ahmed", 34L).orElseThrow().id());
        assertEquals("GET /api/rdv?patientId=patient-ahmed ", recues.get(0));
    }

    @Test
    void leDeplacementPartEnPatchEtLesRefusSontDistinguesDesPannes() {
        LocalDateTime debut = LocalDateTime.of(2027, 1, 4, 10, 0);
        reponse = "{\"id\":9}";
        agenda.deplacer(3L, debut, 2L);
        assertEquals("PATCH /api/rdv/3/deplacer {\"nouveauDebut\":\"2027-01-04T10:00:00\",\"fauteuilId\":2}", recues.get(0));

        statut = 409;
        assertThrows(IllegalStateException.class, () -> agenda.deplacer(3L, debut, 2L));

        statut = 503;
        assertThrows(AgendaIndisponibleException.class, () -> agenda.deplacer(3L, debut, 2L));
    }
}
