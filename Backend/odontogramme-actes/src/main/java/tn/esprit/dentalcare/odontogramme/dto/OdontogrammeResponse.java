package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Schema(description = "État des 32 dents d'un patient à une date donnée")
public record OdontogrammeResponse(
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(description = "Moment auquel l'état est calculé", example = "2026-09-15T23:59:59") LocalDateTime etatAu,
        @Schema(description = "Nombre de dents par état", example = "{\"SAINE\": 30, \"OBTUREE\": 1, \"ABSENTE\": 1}")
        Map<EtatDent, Long> resume,
        @Schema(description = "Les 32 dents, de 11 à 48") List<DentEtatResponse> dents
) {
}
