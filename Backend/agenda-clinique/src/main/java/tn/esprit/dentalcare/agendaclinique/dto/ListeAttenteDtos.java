package tn.esprit.dentalcare.agendaclinique.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import tn.esprit.dentalcare.agendaclinique.domain.InscriptionAttente;
import tn.esprit.dentalcare.agendaclinique.domain.OffreCreneau;
import tn.esprit.dentalcare.agendaclinique.domain.RendezVous;
import tn.esprit.dentalcare.agendaclinique.domain.StatutInscription;
import tn.esprit.dentalcare.agendaclinique.domain.StatutOffre;

public final class ListeAttenteDtos {

    private ListeAttenteDtos() {
    }

    /** praticienId facultatif : null = n'importe quel praticien. */
    public record InscriptionRequest(
            @Schema(example = "patient-ahmed") @NotBlank String patientId,
            @Schema(example = "DEVIT") @NotBlank String acteCode,
            @Schema(example = "PRAT-001") String praticienId) {
    }

    public record InscriptionResponse(
            @Schema(example = "1") Long id,
            @Schema(example = "patient-ahmed") String patientId,
            @Schema(example = "DEVIT") String acteCode,
            @Schema(example = "PRAT-001") String praticienId,
            @Schema(example = "2026-12-28T10:15:00") LocalDateTime inscritLe,
            @Schema(example = "EN_ATTENTE") StatutInscription statut) {

        public static InscriptionResponse from(InscriptionAttente i) {
            return new InscriptionResponse(
                    i.getId(), i.getPatientId(), i.getActeCode(), i.getPraticienId(), i.getInscritLe(), i.getStatut());
        }
    }

    public record OffreResponse(
            @Schema(example = "1") Long id,
            @Schema(example = "4") Long inscriptionId,
            @Schema(example = "patient-ahmed") String patientId,
            @Schema(example = "DEVIT") String acteCode,
            @Schema(example = "8") Long rendezVousLibereId,
            @Schema(example = "PRAT-001") String praticienId,
            @Schema(example = "1") Long fauteuilId,
            @Schema(example = "2027-01-11T09:00:00") LocalDateTime debut,
            @Schema(example = "2027-01-11T10:00:00") LocalDateTime fin,
            @Schema(example = "2026-12-28T10:30:00") LocalDateTime expireLe,
            @Schema(example = "EN_ATTENTE") StatutOffre statut,
            @Schema(example = "9") Long rendezVousCreeId) {

        public static OffreResponse from(OffreCreneau o) {
            RendezVous libere = o.getRendezVousLibere();
            InscriptionAttente i = o.getInscription();
            return new OffreResponse(
                    o.getId(),
                    i.getId(),
                    i.getPatientId(),
                    i.getActeCode(),
                    libere.getId(),
                    libere.getPraticienId(),
                    libere.getFauteuil().getId(),
                    libere.getDebut(),
                    libere.getFin(),
                    o.getExpireLe(),
                    o.getStatut(),
                    o.getRendezVousCreeId());
        }
    }
}
