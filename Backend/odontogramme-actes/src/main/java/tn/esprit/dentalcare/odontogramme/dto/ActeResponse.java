package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.odontogramme.domain.Acte;
import tn.esprit.dentalcare.odontogramme.domain.EvenementDentaire;
import tn.esprit.dentalcare.odontogramme.domain.TypeActe;

import java.time.LocalDateTime;

@Schema(description = "Acte enregistré, avec l'événement qu'il a créé sur la dent")
public record ActeResponse(
        @Schema(example = "7") Long id,
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "praticien-moreau") String dentisteId,
        @Schema(example = "36") Integer dent,
        @Schema(example = "DEVITALISATION") TypeActe typeActe,
        @Schema(example = "2026-11-30T10:30:00") LocalDateTime date,
        @Schema(example = "3") Long etapePlanId,
        @Schema(example = "Pulpite irréversible, 3 canaux traités") String notes,
        @Schema(description = "Événement créé par cet acte") EvenementResponse evenement
) {
    public static ActeResponse from(Acte acte, EvenementDentaire evenement) {
        return new ActeResponse(acte.getId(), acte.getPatientId(), acte.getDentisteId(), acte.getDent(),
                acte.getTypeActe(), acte.getDate(), acte.getEtapePlanId(), acte.getNotes(),
                evenement == null ? null : EvenementResponse.from(evenement));
    }
}
