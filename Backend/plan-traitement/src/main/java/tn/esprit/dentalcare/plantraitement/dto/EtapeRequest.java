package tn.esprit.dentalcare.plantraitement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EtapeRequest(
        @Schema(example = "1") @NotNull @Min(1) Integer ordre,
        @Schema(example = "DEVIT") @NotBlank String acteCode,
        @Schema(example = "36") Integer dent
) {
}
