package tn.esprit.dentalcare.plantraitement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record CreatePlanRequest(
        @NotBlank String patientId,
        @Valid List<EtapeRequest> etapes
) {
}
