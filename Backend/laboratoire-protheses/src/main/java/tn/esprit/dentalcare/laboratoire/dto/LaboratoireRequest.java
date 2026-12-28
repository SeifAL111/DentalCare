package tn.esprit.dentalcare.laboratoire.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Ce que le client envoie pour créer ou modifier un laboratoire. L'état « suspendu » a ses propres endpoints. */
public record LaboratoireRequest(
        @Schema(example = "Laboratoire Sfax Prothèse")
        @NotBlank(message = "le nom est obligatoire") @Size(max = 120, message = "120 caractères au maximum") String nom,
        @Schema(example = "Route de Tunis, Sfax")
        @Size(max = 255, message = "255 caractères au maximum") String adresse,
        @Schema(example = "74222111")
        @Pattern(regexp = "\\+?[0-9 ]{8,20}", message = "8 à 20 chiffres, par exemple 74222111") String telephone,
        @Schema(example = "contact@sfax-prothese.tn")
        @Email(message = "adresse e-mail invalide") @Size(max = 255, message = "255 caractères au maximum") String email) {
}
