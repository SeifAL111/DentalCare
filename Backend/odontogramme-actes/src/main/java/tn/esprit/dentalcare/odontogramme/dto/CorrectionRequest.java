package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;

@Schema(description = "Correction d'une erreur : ajoute un événement CORRECTION, sans toucher aux anciens")
public record CorrectionRequest(

        @Schema(description = "État correct de la dent", example = "CARIEE")
        @NotNull(message = "etatCorrige est obligatoire")
        EtatDent etatCorrige,

        @Schema(description = "Dentiste qui corrige (Keycloak)", example = "praticien-moreau")
        @NotBlank(message = "dentisteId est obligatoire")
        @Size(max = 64, message = "dentisteId : 64 caractères maximum")
        String dentisteId,

        @Schema(description = "Pourquoi la correction", example = "Erreur de saisie : la carie était sur la 46, pas la 47")
        @NotBlank(message = "motif est obligatoire")
        @Size(max = 400, message = "motif : 400 caractères maximum")
        String motif
) {
}
