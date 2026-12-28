package tn.esprit.dentalcare.plantraitement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ActeCatalogueRequest(
        @Schema(example = "BLANCHIMENT") @NotBlank String code,
        @Schema(example = "Blanchiment dentaire") @NotBlank String libelle,
        @Schema(example = "45") @NotNull @Min(1) Integer dureeMinutes,
        @Schema(example = "250.00") @NotNull @DecimalMin("0.0") BigDecimal tarif,
        @Schema(example = "0") @NotNull @Min(0) Integer delaiCicatrisationJours,
        @Schema(example = "Omnipratique") String competenceRequise
) {
}
