package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.odontogramme.domain.Ordonnance;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Ordonnance enregistrée")
public record OrdonnanceResponse(
        @Schema(example = "4") Long id,
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "praticien-moreau") String dentisteId,
        @Schema(example = "2026-12-04T10:45:00") LocalDateTime date,
        List<LigneOrdonnanceDto> lignes
) {
    public static OrdonnanceResponse from(Ordonnance o) {
        return new OrdonnanceResponse(o.getId(), o.getPatientId(), o.getDentisteId(), o.getDate(),
                o.getLignes().stream().map(LigneOrdonnanceDto::from).toList());
    }
}
