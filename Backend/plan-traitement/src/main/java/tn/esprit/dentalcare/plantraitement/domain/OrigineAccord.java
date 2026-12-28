package tn.esprit.dentalcare.plantraitement.domain;

/** Comment le patient a dit oui au devis. */
public enum OrigineAccord {
    /** Le patient a accepté lui-même, avec son compte. */
    PATIENT,
    /** Le patient a donné son accord à la clinique ; un membre de l'équipe l'a enregistré. */
    CLINIQUE
}
