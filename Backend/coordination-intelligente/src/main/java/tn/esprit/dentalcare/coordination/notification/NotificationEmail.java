package tn.esprit.dentalcare.coordination.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.domain.StatutNotification;

/** Adaptateur e-mail (JavaMail). Une panne du serveur de messagerie ne bloque jamais l'action de l'utilisateur. */
@Component
@ConditionalOnProperty(name = "dentalcare.notifications.email.enabled", havingValue = "true")
public class NotificationEmail implements NotificationPort {

    private static final Logger log = LoggerFactory.getLogger(NotificationEmail.class);

    private final JavaMailSender messagerie;
    private final String domaine;

    public NotificationEmail(JavaMailSender messagerie, @Value("${dentalcare.notifications.email.domaine}") String domaine) {
        this.messagerie = messagerie;
        this.domaine = domaine;
    }

    @Override
    public StatutNotification envoyer(String patientId, String sujet, String contenu) {
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom("clinique@" + domaine);
        email.setTo(patientId + "@" + domaine); // le dossier médical n'a pas d'adresse e-mail : adresse de démonstration
        email.setSubject(sujet);
        email.setText(contenu);
        try {
            messagerie.send(email);
            return StatutNotification.EMAIL_ENVOYE;
        } catch (MailException panne) {
            log.warn("E-mail non envoyé à {} : {}", patientId, panne.getMessage());
            return StatutNotification.EMAIL_ECHEC;
        }
    }
}
