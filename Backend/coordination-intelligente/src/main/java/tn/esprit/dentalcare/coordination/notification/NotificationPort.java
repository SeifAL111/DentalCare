package tn.esprit.dentalcare.coordination.notification;

import tn.esprit.dentalcare.coordination.domain.StatutNotification;

/** Port de sortie : comment un message arrive au patient. L'adaptateur est choisi par dentalcare.notifications.email.enabled. */
public interface NotificationPort {

    StatutNotification envoyer(String patientId, String sujet, String contenu);
}
