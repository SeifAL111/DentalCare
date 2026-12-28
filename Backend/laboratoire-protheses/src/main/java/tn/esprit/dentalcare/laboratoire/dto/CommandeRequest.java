package tn.esprit.dentalcare.laboratoire.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;

/** Ce que le client envoie pour commander une prothèse. Le statut et la date de demande sont fixés par le service. */
public record CommandeRequest(
        @Schema(example = "patient-ahmed")
        @NotBlank(message = "le patient est obligatoire") @Size(max = 80, message = "80 caractères au maximum") String patientId,
        @Schema(description = "Plan d'où vient la commande (facultatif)", example = "12") Long planId,
        @Schema(description = "Étape du plan (facultatif)", example = "31") Long etapePlanId,
        @Schema(description = "Numéro FDI (facultatif) : 11 à 48, ou 51 à 85 pour les dents de lait", example = "36")
        @Min(value = 11, message = "numéro FDI entre 11 et 85") @Max(value = 85, message = "numéro FDI entre 11 et 85") Integer dent,
        @Schema(example = "Couronne céramique dent 36")
        @NotBlank(message = "le type de prothèse est obligatoire") @Size(max = 255, message = "255 caractères au maximum") String typeProthese,
        @Schema(description = "Date promise par le laboratoire. Si elle est passée, la commande est en retard", example = "2027-01-15")
        LocalDate datePromesse) {

    public CommandeProthese versCommande() {
        return CommandeProthese.builder()
                .patientId(patientId.trim())
                .planId(planId)
                .etapePlanId(etapePlanId)
                .dent(dent)
                .typeProthese(typeProthese.trim())
                .datePromesse(datePromesse)
                .build();
    }
}
