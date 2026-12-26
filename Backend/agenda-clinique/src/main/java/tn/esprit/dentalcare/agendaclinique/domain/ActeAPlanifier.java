package tn.esprit.dentalcare.agendaclinique.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Acte d'un plan accepté pour lequel un rendez-vous doit être réservé (reçu par RabbitMQ). */
@Entity
@Table(name = "acte_a_planifier")
public class ActeAPlanifier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant du plan dans plan-traitement (jamais sa table). */
    @Column(nullable = false)
    private Long planId;

    @Column(nullable = false, length = 80)
    private String patientId;

    @Column(nullable = false, length = 40)
    private String acteCode;

    @Column(nullable = false)
    private LocalDateTime recuLe = LocalDateTime.now();

    protected ActeAPlanifier() {
    }

    public ActeAPlanifier(Long planId, String patientId, String acteCode) {
        this.planId = planId;
        this.patientId = patientId;
        this.acteCode = acteCode;
    }

    public Long getId() {
        return id;
    }

    public Long getPlanId() {
        return planId;
    }

    public String getPatientId() {
        return patientId;
    }

    public String getActeCode() {
        return acteCode;
    }

    public LocalDateTime getRecuLe() {
        return recuLe;
    }
}
