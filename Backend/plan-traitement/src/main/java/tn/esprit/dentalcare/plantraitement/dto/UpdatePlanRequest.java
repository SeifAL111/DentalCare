package tn.esprit.dentalcare.plantraitement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record UpdatePlanRequest(
        @Schema(example = "patient-elodie-mercier") @NotBlank String patientId
) {
}
