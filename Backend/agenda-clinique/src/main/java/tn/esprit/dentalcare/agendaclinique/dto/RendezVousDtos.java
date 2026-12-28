package tn.esprit.dentalcare.agendaclinique.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import tn.esprit.dentalcare.agendaclinique.domain.ActeAPlanifier;
import tn.esprit.dentalcare.agendaclinique.domain.RendezVous;
import tn.esprit.dentalcare.agendaclinique.domain.StatutRdv;

public final class RendezVousDtos {

    private RendezVousDtos() {
    }

    /** Exemple : {"patientId":"PAT-AHMED","praticienId":"PRAT-001","fauteuilId":1,"acteCode":"DEVIT","debut":"2026-11-23T09:00:00"} */
    public record ReservationRequest(
            @Schema(example = "patient-ahmed") @NotBlank String patientId,
            @Schema(example = "PRAT-001") @NotBlank String praticienId,
            @Schema(example = "1") @NotNull Long fauteuilId,
            @Schema(example = "DEVIT") @NotBlank String acteCode,
            @Schema(example = "2027-01-11T09:00:00") @NotNull @Future LocalDateTime debut,
            @Schema(example = "31") Long etapePlanId,
            @Schema(example = "Douleur dent 36") @Size(max = 255) String motif) {
    }

    /** fauteuilId facultatif : null = garder le même fauteuil. */
    public record DeplacementRequest(
            @Schema(example = "2027-01-18T09:00:00") @NotNull @Future LocalDateTime nouveauDebut,
            @Schema(example = "1") Long fauteuilId) {
    }

    /** acteCode facultatif (URGENCE par défaut), praticienId facultatif (n'importe lequel). */
    public record UrgenceRequest(
            @Schema(example = "patient-ahmed") @NotBlank String patientId,
            @Schema(example = "DEVIT") String acteCode,
            @Schema(example = "PRAT-001") String praticienId,
            @Schema(example = "Douleur dent 36") @Size(max = 255) String motif) {
    }

    public record RendezVousResponse(
            @Schema(example = "1") Long id,
            @Schema(example = "patient-ahmed") String patientId,
            @Schema(example = "PRAT-001") String praticienId,
            @Schema(example = "1") Long fauteuilId,
            @Schema(example = "F1") String fauteuilNumero,
            @Schema(example = "DEVIT") String acteCode,
            @Schema(example = "2027-01-11T09:00:00") LocalDateTime debut,
            @Schema(example = "2027-01-11T10:00:00") LocalDateTime fin,
            @Schema(example = "60") int dureeMinutes,
            @Schema(example = "CONFIRME") StatutRdv statut,
            @Schema(example = "false") boolean urgence,
            @Schema(example = "31") Long etapePlanId,
            @Schema(example = "Douleur dent 36") String motif,
            @Schema(example = "2026-12-28T10:15:00") LocalDateTime creeLe) {

        public static RendezVousResponse from(RendezVous r) {
            return new RendezVousResponse(
                    r.getId(),
                    r.getPatientId(),
                    r.getPraticienId(),
                    r.getFauteuil().getId(),
                    r.getFauteuil().getNumero(),
                    r.getActeCode(),
                    r.getDebut(),
                    r.getFin(),
                    r.getDureeMinutes(),
                    r.getStatut(),
                    r.isUrgence(),
                    r.getEtapePlanId(),
                    r.getMotif(),
                    r.getCreeLe());
        }
    }

    public record CreneauResponse(
            @Schema(example = "PRAT-001") String praticienId,
            @Schema(example = "1") Long fauteuilId,
            @Schema(example = "F1") String fauteuilNumero,
            @Schema(example = "Salle 1") String salle,
            @Schema(example = "DEVIT") String acteCode,
            @Schema(example = "2027-01-11T09:00:00") LocalDateTime debut,
            @Schema(example = "2027-01-11T10:00:00") LocalDateTime fin,
            @Schema(example = "60") int dureeMinutes) {
    }

    /** Acte d'un plan accepté (événement RabbitMQ « plan.accepte »), encore à faire et sans rendez-vous. */
    public record ActeAPlanifierResponse(
            @Schema(example = "1") Long id,
            @Schema(example = "12") Long planId,
            @Schema(example = "patient-ahmed") String patientId,
            @Schema(example = "DEVIT") String acteCode,
            @Schema(example = "2026-12-28T10:15:00") LocalDateTime recuLe,
            @Schema(example = "31") Long etapeId,
            @Schema(example = "2027-01-11T16:00:00") LocalDateTime prothesePreteLe) {

        public static ActeAPlanifierResponse from(ActeAPlanifier a) {
            return new ActeAPlanifierResponse(a.getId(), a.getPlanId(), a.getPatientId(), a.getActeCode(), a.getRecuLe(),
                    a.getEtapeId(), a.getProthesePreteLe());
        }
    }
}
