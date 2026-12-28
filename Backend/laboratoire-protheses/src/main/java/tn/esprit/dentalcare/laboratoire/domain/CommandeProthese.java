package tn.esprit.dentalcare.laboratoire.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommandeProthese {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 80)
    private String patientId; // Référence externe stockée uniquement par ID (règle inter-services)

    // Renseignés quand la commande vient d'un plan accepté (événement RabbitMQ)
    private Long planId;
    private Long etapePlanId;
    private Integer dent;

    private String typeProthese;

    @Enumerated(EnumType.STRING)
    private StatutProthese statut;

    private LocalDate dateDemande;
    private LocalDate datePromesse; // Nécessaire pour la détection de retard

    private LocalDateTime retardSignaleLe; // Le retard n'est annoncé qu'une fois

    @ManyToOne
    @JoinColumn(name = "laboratoire_id")
    private Laboratoire laboratoire;
}