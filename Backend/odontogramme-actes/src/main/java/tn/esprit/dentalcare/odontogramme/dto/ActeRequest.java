package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tn.esprit.dentalcare.odontogramme.domain.TypeActe;

import java.time.LocalDateTime;

@Schema(description = "Acte clinique à enregistrer sur une dent. Crée aussi l'événement de la dent.")
public record ActeRequest(

        @Schema(description = "Identifiant du patient (Keycloak)", example = "patient-ahmed")
        @NotBlank(message = "patientId est obligatoire")
        @Size(max = 64, message = "patientId : 64 caractères maximum")
        String patientId,

        @Schema(description = "Identifiant du dentiste (Keycloak). Si un dentiste est connecté, son compte le remplace", example = "praticien-moreau")
        @NotBlank(message = "dentisteId est obligatoire")
        @Size(max = 64, message = "dentisteId : 64 caractères maximum")
        String dentisteId,

        @Schema(description = "Numéro FDI : 11-18, 21-28, 31-38 ou 41-48", example = "36")
        @NotNull(message = "dent est obligatoire")
        Integer dent,

        @Schema(description = "Type d'acte", example = "DEVITALISATION")
        @NotNull(message = "typeActe est obligatoire")
        TypeActe typeActe,

        @Schema(description = "Date de l'acte. Vide = maintenant. Jamais dans le futur, "
                + "et jamais avant le dernier événement de la dent.", example = "2026-11-30T10:30:00")
        @PastOrPresent(message = "date ne peut pas être dans le futur")
        LocalDateTime date,

        @Schema(description = "Étape du plan de traitement (service Plan de Traitement, ID seulement)", example = "3")
        @Positive(message = "etapePlanId doit être positif")
        Long etapePlanId,

        @Schema(description = "Notes cliniques", example = "Pulpite irréversible, 3 canaux traités")
        @Size(max = 1000, message = "notes : 1000 caractères maximum")
        String notes
) {
}
