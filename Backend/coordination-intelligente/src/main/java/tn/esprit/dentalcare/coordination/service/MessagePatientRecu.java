package tn.esprit.dentalcare.coordination.service;

/** Publié dans l'application quand le message d'un patient est enregistré. */
public record MessagePatientRecu(String patientId, String contenu) {
}
