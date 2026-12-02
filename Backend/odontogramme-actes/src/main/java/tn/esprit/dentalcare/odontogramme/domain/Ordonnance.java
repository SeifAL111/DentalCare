package tn.esprit.dentalcare.odontogramme.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A prescription written by a dentist for a patient.
 * Reserved to the DENTISTE role (enforced with Keycloak in S8).
 * Checked against the Dossier Médical for contraindications (OpenFeign in S6).
 */
@Entity
@Table(name = "ordonnance",
        indexes = @Index(name = "idx_ordonnance_patient_date", columnList = "patient_id, date"))
public class Ordonnance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Patient identifier (Keycloak id), ID only. */
    @Column(name = "patient_id", nullable = false, updatable = false, length = 64)
    private String patientId;

    /** Dentist's Keycloak id. */
    @Column(name = "dentiste_id", nullable = false, updatable = false, length = 64)
    private String dentisteId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime date;

    @ElementCollection
    @CollectionTable(name = "ordonnance_ligne", joinColumns = @JoinColumn(name = "ordonnance_id"))
    @OrderColumn(name = "position")
    private List<LigneOrdonnance> lignes = new ArrayList<>();

    /** Required by JPA. */
    protected Ordonnance() {
    }

    public Ordonnance(String patientId, String dentisteId, LocalDateTime date, List<LigneOrdonnance> lignes) {
        this.patientId = patientId;
        this.dentisteId = dentisteId;
        this.date = date;
        this.lignes = new ArrayList<>(lignes);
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

    public LocalDateTime getDate() {
        return date;
    }

    public List<LigneOrdonnance> getLignes() {
        return List.copyOf(lignes);
    }
}
