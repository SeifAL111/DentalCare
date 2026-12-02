package tn.esprit.dentalcare.plantraitement.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdatePlanRequest(
        @NotBlank String patientId
) {
}
