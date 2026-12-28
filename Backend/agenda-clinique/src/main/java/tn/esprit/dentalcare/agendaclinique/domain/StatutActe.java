package tn.esprit.dentalcare.agendaclinique.domain;

/** A_PLANIFIER -> REALISE (étape faite) | ANNULE (plan abandonné). Seul A_PLANIFIER est proposé à la réservation. */
public enum StatutActe {
    A_PLANIFIER,
    REALISE,
    ANNULE
}
