package tn.esprit.dentalcare.coordination.notification;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.domain.StatutNotification;

/** Adaptateur par défaut : rien ne sort de l'application, l'équipe lit le message dans la page « Messages aux patients ». */
@Component
@ConditionalOnProperty(name = "dentalcare.notifications.email.enabled", havingValue = "false", matchIfMissing = true)
public class NotificationDansApplication implements NotificationPort {

    @Override
    public StatutNotification envoyer(String patientId, String sujet, String contenu) {
        return StatutNotification.DANS_APPLICATION;
    }
}
