package tn.esprit.dentalcare.coordination.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.esprit.dentalcare.coordination.messaging.LaboEvent;
import tn.esprit.dentalcare.coordination.messaging.LaboEventListener;

/** E-mail activé, avec un faux serveur de messagerie qui tourne dans le test. */
@SpringBootTest(properties = "dentalcare.notifications.email.enabled=true")
@DirtiesContext
class NotificationEmailTest {

    private static final GreenMail SERVEUR = new GreenMail(ServerSetup.SMTP.dynamicPort());

    @DynamicPropertySource
    static void serveur(DynamicPropertyRegistry r) {
        SERVEUR.start();
        r.add("spring.mail.host", () -> "localhost");
        r.add("spring.mail.port", () -> SERVEUR.getSmtp().getPort());
    }

    @AfterAll
    static void arreter() {
        SERVEUR.stop();
    }

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private LaboEventListener labo;

    private ResultActions messagesDe(String patient) throws Exception {
        return MockMvcBuilders.webAppContextSetup(context).build().perform(get("/api/notifications").param("patientId", patient));
    }

    private void prothesePrete(long commande, String patient) {
        labo.onLaboEvent(new LaboEvent("prothese.prete", commande, 2L, patient, "Couronne dent 36", LocalDate.now(), null, LocalDateTime.now()));
    }

    @Test
    void lEmailPartVraiment_etUnePanneNeBloqueRien() throws Exception {
        prothesePrete(21L, "n-email");
        MimeMessage[] recus = SERVEUR.getReceivedMessages();
        assertEquals(1, recus.length);
        assertEquals("n-email@example.com", recus[0].getAllRecipients()[0].toString());
        assertTrue(recus[0].getContent().toString().contains("Couronne dent 36"));
        messagesDe("n-email").andExpect(jsonPath("$[0].statut").value("EMAIL_ENVOYE"));

        SERVEUR.stop();
        prothesePrete(22L, "n-panne");
        messagesDe("n-panne").andExpect(jsonPath("$[0].statut").value("EMAIL_ECHEC"));
    }
}
