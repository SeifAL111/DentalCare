package tn.esprit.dentalcare.coordination.domain;

/** Propositions créées par un événement. Seule REPORTER_POSE agit sur un autre service quand on l'approuve. */
public enum TypeProposition {
    REPORTER_POSE("Reporter la pose", "AGENDA", null),
    RELANCER_LABORATOIRE("Relancer le laboratoire", "LABORATOIRE", "Approuvée : l'équipe appelle le laboratoire."),
    PREVENIR_PATIENT("Prévenir le patient", "AGENDA", "Approuvée : l'équipe prévient le patient."),
    RELANCER_PATIENT("Relancer le patient", "SUIVI", "Approuvée : l'équipe relance le patient.");

    private final String titre;
    private final String serviceCible;
    private final String resultat;

    TypeProposition(String titre, String serviceCible, String resultat) {
        this.titre = titre;
        this.serviceCible = serviceCible;
        this.resultat = resultat;
    }

    public String getTitre() {
        return titre;
    }

    public String getServiceCible() {
        return serviceCible;
    }

    /** Ce qui est écrit sur la proposition approuvée, quand l'action est faite par une personne. */
    public String getResultat() {
        return resultat;
    }
}
