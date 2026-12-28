package tn.esprit.dentalcare.odontogramme.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/**
 * One event in the history of a tooth (FDI numbering).
 *
 * Append-only: an event is created once and never updated or deleted.
 * - @Immutable tells Hibernate to never send an UPDATE for this entity.
 * - There are no setters, and every column is updatable = false.
 * - The repository exposes no delete method.
 * A mistake is corrected by a new event (type CORRECTION).
 */
@Entity
@Immutable
@Table(name = "evenement_dentaire",
        indexes = @Index(name = "idx_evenement_patient_dent_date", columnList = "patient_id, dent, date"))
public class EvenementDentaire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Patient identifier (Keycloak id, e.g. "patient-ahmed"), as used by the other services. ID only, no foreign key. */
    @Column(name = "patient_id", nullable = false, updatable = false, length = 64)
    private String patientId;

    /** FDI tooth number: 11-18, 21-28, 31-38, 41-48. */
    @Column(nullable = false, updatable = false)
    private Integer dent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private TypeEvenement type;

    /** State of the tooth right after this event. Replaying the events gives the current state. */
    @Enumerated(EnumType.STRING)
    @Column(name = "etat_resultant", nullable = false, updatable = false, length = 20)
    private EtatDent etatResultant;

    @Column(nullable = false, updatable = false)
    private LocalDateTime date;

    /** Act that produced this event. Null for a CORRECTION event. */
    @Column(name = "acte_id", updatable = false)
    private Long acteId;

    @Column(length = 500, updatable = false)
    private String commentaire;

    /** Required by JPA. */
    protected EvenementDentaire() {
    }

    public EvenementDentaire(String patientId, Integer dent, TypeEvenement type, EtatDent etatResultant,
                             LocalDateTime date, Long acteId, String commentaire) {
        this.patientId = patientId;
        this.dent = dent;
        this.type = type;
        this.etatResultant = etatResultant;
        this.date = date;
        this.acteId = acteId;
        this.commentaire = commentaire;
    }

    public Long getId() {
        return id;
    }

    public String getPatientId() {
        return patientId;
    }

    public Integer getDent() {
        return dent;
    }

    public TypeEvenement getType() {
        return type;
    }

    public EtatDent getEtatResultant() {
        return etatResultant;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public Long getActeId() {
        return acteId;
    }

    public String getCommentaire() {
        return commentaire;
    }
}
