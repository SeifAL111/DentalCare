package tn.esprit.dentalcare.odontogramme.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * One line of a prescription: a medicine, how to take it and for how long.
 * Stored in the table ordonnance_ligne, owned by its Ordonnance.
 */
@Embeddable
public class LigneOrdonnance {

    @Column(nullable = false, length = 100)
    private String medicament;

    /** Example: "1 comprimé 3 fois par jour". */
    @Column(nullable = false, length = 255)
    private String posologie;

    /** Example: "7 jours". */
    @Column(nullable = false, length = 100)
    private String duree;

    /** Required by JPA. */
    protected LigneOrdonnance() {
    }

    public LigneOrdonnance(String medicament, String posologie, String duree) {
        this.medicament = medicament;
        this.posologie = posologie;
        this.duree = duree;
    }

    public String getMedicament() {
        return medicament;
    }

    public String getPosologie() {
        return posologie;
    }

    public String getDuree() {
        return duree;
    }
}
