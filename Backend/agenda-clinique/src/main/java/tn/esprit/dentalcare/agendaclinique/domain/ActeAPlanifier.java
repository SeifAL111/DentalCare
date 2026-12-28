package tn.esprit.dentalcare.agendaclinique.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    /** Étape du plan dans plan-traitement ; null pour les actes reçus avant l'ajout de ce champ. */
    private Long etapeId;

    /** Colonne ajoutée après coup : null (ancienne ligne) équivaut à A_PLANIFIER. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private StatutActe statut = StatutActe.A_PLANIFIER;

    @Column(nullable = false)
    private LocalDateTime recuLe = LocalDateTime.now();

    /** La prothèse de cet acte est prête au laboratoire (événement prothese.prete) ; null sinon. */
    private LocalDateTime prothesePreteLe;

    protected ActeAPlanifier() {
    }

    public ActeAPlanifier(Long planId, String patientId, String acteCode, Long etapeId) {
        this.planId = planId;
        this.patientId = patientId;
        this.acteCode = acteCode;
        this.etapeId = etapeId;
    }

    public boolean estAPlanifier() {
        return statut == null || statut == StatutActe.A_PLANIFIER;
    }

    /** L'étape est mémorisée : le même message reçu deux fois retrouve la même ligne. */
    public void realiser(Long etapeId) {
        this.etapeId = etapeId;
        this.statut = StatutActe.REALISE;
    }

    public void annuler() {
        this.statut = StatutActe.ANNULE;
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

    public Long getEtapeId() {
        return etapeId;
    }

    public LocalDateTime getProthesePreteLe() {
        return prothesePreteLe;
    }

    public void setProthesePreteLe(LocalDateTime prothesePreteLe) {
        this.prothesePreteLe = prothesePreteLe;
    }

    public LocalDateTime getRecuLe() {
        return recuLe;
    }
}
