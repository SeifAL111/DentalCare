package tn.esprit.dentalcare.plantraitement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record CreatePlanRequest(
        @Schema(example = "patient-ahmed") @NotBlank String patientId,
        @Valid List<EtapeRequest> etapes
) {
}
