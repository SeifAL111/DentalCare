package tn.esprit.dentalcare.coordination.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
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
import tn.esprit.dentalcare.coordination.messaging.SuiviEvent;
import tn.esprit.dentalcare.coordination.messaging.SuiviEventListener;

/** E-mail activé, avec un faux serveur de messagerie qui tourne dans le test. */
@SpringBootTest(properties = "dentalcare.notifications.email.enabled=true")
@DirtiesContext
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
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

    @Autowired
    private SuiviEventListener suivi;

    private ResultActions messagesDe(String patient) throws Exception {
        return MockMvcBuilders.webAppContextSetup(context).build().perform(get("/api/notifications").param("patientId", patient));
    }

    private void prothesePrete(long commande, String patient) {
        labo.onLaboEvent(new LaboEvent("prothese.prete", commande, 2L, patient, "Couronne dent 36", LocalDate.now(), null, LocalDateTime.now()));
    }

    @Test
    @Order(2) // en dernier : ce test arrête le serveur de messagerie
    void lEmailPartVraiment_etUnePanneNeBloqueRien() throws Exception {
        prothesePrete(21L, "n-email");
        List<MimeMessage> recus = recusPar("n-email@example.com");
        assertEquals(1, recus.size());
        assertTrue(recus.get(0).getContent().toString().contains("Couronne dent 36"));
        messagesDe("n-email").andExpect(jsonPath("$[0].statut").value("EMAIL_ENVOYE"));

        SERVEUR.stop();
        prothesePrete(22L, "n-panne");
        messagesDe("n-panne").andExpect(jsonPath("$[0].statut").value("EMAIL_ECHEC"));
    }

    @Test
    @Order(1)
    void leRappelDeControlePartUneFois_sansDonneeMedicale() throws Exception {
        SuiviEvent rappel = new SuiviEvent("suivi.controle.prevu", 31L, "n-rappel", 3, "Contrôle J+3", LocalDateTime.now());
        suivi.onSuiviEvent(rappel);
        suivi.onSuiviEvent(rappel); // message livré deux fois

        List<MimeMessage> recus = recusPar("n-rappel@example.com");
        assertEquals(1, recus.size());
        assertEquals("Rappel de votre contrôle J+3", recus.get(0).getSubject());
        assertFalse(recus.get(0).getContent().toString().toLowerCase().contains("dévitalisation"));
        messagesDe("n-rappel").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].statut").value("EMAIL_ENVOYE"));
    }

    private static List<MimeMessage> recusPar(String adresse) {
        return Arrays.stream(SERVEUR.getReceivedMessages()).filter(m -> destinataire(m).equals(adresse)).toList();
    }

    private static String destinataire(MimeMessage message) {
        try {
            return message.getAllRecipients()[0].toString();
        } catch (MessagingException e) {
            throw new IllegalStateException(e);
        }
    }
}
