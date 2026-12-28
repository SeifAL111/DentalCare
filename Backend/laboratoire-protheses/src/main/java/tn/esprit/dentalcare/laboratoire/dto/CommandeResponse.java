package tn.esprit.dentalcare.laboratoire.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.domain.StatutProthese;

public record CommandeResponse(
        @Schema(example = "8") Long id,
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "12") Long planId,
        @Schema(example = "31") Long etapePlanId,
        @Schema(example = "36") Integer dent,
        @Schema(example = "Couronne dent 36") String typeProthese,
        @Schema(example = "EN_ATTENTE") StatutProthese statut,
        @Schema(example = "2026-12-28") LocalDate dateDemande,
        @Schema(example = "2027-01-11") LocalDate datePromesse,
        @Schema(description = "Rempli quand le retard a été annoncé", example = "2027-01-12T08:00:00") LocalDateTime retardSignaleLe,
        LaboratoireResponse laboratoire) {

    public static CommandeResponse from(CommandeProthese c) {
        return new CommandeResponse(c.getId(), c.getPatientId(), c.getPlanId(), c.getEtapePlanId(), c.getDent(),
                c.getTypeProthese(), c.getStatut(), c.getDateDemande(), c.getDatePromesse(), c.getRetardSignaleLe(),
                c.getLaboratoire() == null ? null : LaboratoireResponse.from(c.getLaboratoire()));
    }
}
