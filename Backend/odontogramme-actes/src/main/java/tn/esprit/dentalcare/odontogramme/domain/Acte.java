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
 * A clinical act performed by a dentist on one tooth.
 * Recording an act also records its EvenementDentaire (same transaction, in the service).
 *
 * Like the events, an act is part of the medical record: it is never updated or deleted.
 */
@Entity
@Immutable
@Table(name = "acte",
        indexes = @Index(name = "idx_acte_patient_date", columnList = "patient_id, date"))
public class Acte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Patient identifier (Keycloak id, e.g. "patient-ahmed"), as used by the other services. ID only. */
    @Column(name = "patient_id", nullable = false, updatable = false, length = 64)
    private String patientId;

    /** Dentist's Keycloak id (e.g. "praticien-moreau"), same format as praticienId in Agenda and Dossier. */
    @Column(name = "dentiste_id", nullable = false, updatable = false, length = 64)
    private String dentisteId;

    /** FDI tooth number. */
    @Column(nullable = false, updatable = false)
    private Integer dent;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_acte", nullable = false, updatable = false, length = 30)
    private TypeActe typeActe;

    @Column(nullable = false, updatable = false)
    private LocalDateTime date;

    /** Step of the treatment plan in the Plan de Traitement service (ID only, no call). */
    @Column(name = "etape_plan_id", updatable = false)
    private Long etapePlanId;

    @Column(length = 1000, updatable = false)
    private String notes;

    /** Required by JPA. */
    protected Acte() {
    }

    public Acte(String patientId, String dentisteId, Integer dent, TypeActe typeActe,
                LocalDateTime date, Long etapePlanId, String notes) {
        this.patientId = patientId;
        this.dentisteId = dentisteId;
        this.dent = dent;
        this.typeActe = typeActe;
        this.date = date;
        this.etapePlanId = etapePlanId;
        this.notes = notes;
    }

    public Long getId() {
        return id;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getDentisteId() {
        return dentisteId;
    }

    public Integer getDent() {
        return dent;
    }

    public TypeActe getTypeActe() {
        return typeActe;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public Long getEtapePlanId() {
        return etapePlanId;
    }

    public String getNotes() {
        return notes;
    }
}
