package tn.esprit.dentalcare.plantraitement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "devis")
public class Devis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "plan_id", nullable = false, unique = true)
    private PlanTraitement plan;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal montantTotal;

    private LocalDate accepteLe;

    /** Compte Keycloak qui a accepté, ou qui a enregistré l'accord. Null pour un devis accepté avant ce champ. */
    @Column(length = 100)
    private String acceptePar;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private OrigineAccord accord;

    public void accepter(OrigineAccord accord, String acceptePar) {
        this.accepteLe = LocalDate.now();
        this.acceptePar = acceptePar;
        this.accord = accord;
    }

    /** La Saga annule l'acceptation : il ne reste aucune trace d'un accord qui ne compte plus. */
    public void annulerAccord() {
        this.accepteLe = null;
        this.acceptePar = null;
        this.accord = null;
    }

    public String getAcceptePar() {
        return acceptePar;
    }

    public OrigineAccord getAccord() {
        return accord;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public PlanTraitement getPlan() {
        return plan;
    }

    public void setPlan(PlanTraitement plan) {
        this.plan = plan;
    }

    public BigDecimal getMontantTotal() {
        return montantTotal;
    }

    public void setMontantTotal(BigDecimal montantTotal) {
        this.montantTotal = montantTotal;
    }

    public LocalDate getAccepteLe() {
        return accepteLe;
    }
}
