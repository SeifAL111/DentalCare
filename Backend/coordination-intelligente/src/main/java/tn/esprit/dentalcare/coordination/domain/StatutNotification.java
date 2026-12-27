package tn.esprit.dentalcare.coordination.domain;

/** Où est arrivé le message destiné au patient. */
public enum StatutNotification {
    /** Écrit dans l'application seulement : aucun e-mail n'est parti. */
    DANS_APPLICATION,
    EMAIL_ENVOYE,
    /** Le serveur de messagerie n'a pas répondu : le message reste lisible dans l'application. */
    EMAIL_ECHEC
}
