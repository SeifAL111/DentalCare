package tn.esprit.dentalcare.agendaclinique.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;
import tn.esprit.dentalcare.agendaclinique.domain.Disponibilite;

public final class DisponibiliteDtos {

    private DisponibiliteDtos() {
    }

    /** Exemple : {"praticienId":"PRAT-001","jour":"MONDAY","debut":"08:30","fin":"12:30"} */
    public record DisponibiliteRequest(
            @Schema(example = "PRAT-001") @NotBlank String praticienId,
            @Schema(example = "MONDAY") @NotNull DayOfWeek jour,
            @Schema(type = "string", example = "08:30") @NotNull LocalTime debut,
            @Schema(type = "string", example = "12:30") @NotNull LocalTime fin) {
    }

    public record DisponibiliteResponse(
            @Schema(example = "1") Long id,
            @Schema(example = "PRAT-001") String praticienId,
            @Schema(example = "MONDAY") DayOfWeek jour,
            @Schema(type = "string", example = "08:30") LocalTime debut,
            @Schema(type = "string", example = "12:30") LocalTime fin) {

        public static DisponibiliteResponse from(Disponibilite d) {
            return new DisponibiliteResponse(d.getId(), d.getPraticienId(), d.getJour(), d.getDebut(), d.getFin());
        }
    }
}
