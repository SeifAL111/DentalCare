package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Ordonnance à créer (réservée au dentiste ; contrôle Keycloak en S8)")
public record OrdonnanceRequest(

        @Schema(description = "Identifiant du patient (Keycloak)", example = "patient-ahmed")
        @NotBlank(message = "patientId est obligatoire")
        @Size(max = 64, message = "patientId : 64 caractères maximum")
        String patientId,

        @Schema(description = "Identifiant du dentiste (Keycloak). Si un dentiste est connecté, son compte le remplace", example = "praticien-moreau")
        @NotBlank(message = "dentisteId est obligatoire")
        @Size(max = 64, message = "dentisteId : 64 caractères maximum")
        String dentisteId,

        @NotEmpty(message = "l'ordonnance doit contenir au moins une ligne")
        @Size(max = 20, message = "20 lignes maximum")
        List<@Valid LigneOrdonnanceDto> lignes
) {
}
