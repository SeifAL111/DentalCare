package tn.esprit.dentalcare.coordination.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "proposition")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Proposition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String patientId;

    @Column(nullable = false)
    private String serviceCible;

    @Column(nullable = false)
    private String titre;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutProposition statut;

    @Column(nullable = false)
    private LocalDateTime creeLe;

    private LocalDateTime decideLe;

    private String decidePar;

    /** null pour une proposition écrite à la main. */
    @Enumerated(EnumType.STRING)
    private TypeProposition type;

    /** Pour REPORTER_POSE : le rendez-vous à déplacer, et le créneau choisi. */
    private Long rendezVousId;

    private LocalDateTime nouveauDebut;

    private Long nouveauFauteuilId;

    /** null pour une proposition écrite à la main, ou créée avant l'arrivée de l'agent. */
    @Enumerated(EnumType.STRING)
    private OrigineProposition origine;

    /** Pourquoi ce choix : la phrase de l'agent, ou la règle appliquée. */
    @Column(length = 500)
    private String raison;

    /** Message écrit au patient si la proposition est approuvée ; null = rien à lui dire. */
    @Column(length = 1000)
    private String messagePatient;

    /** Pour un plan lu dans la note du dentiste : « DETARTRAGE,DEVIT:46 ». L'approbation crée le brouillon. */
    @Column(length = 500)
    private String etapesPlan;

    /** Ce qui s'est passé après l'approbation. */
    private String resultat;
}
