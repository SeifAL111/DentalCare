package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * integre est vrai si l'empreinte recalculée à partir des données enregistrées
 * est identique à celle calculée au moment de la signature.
 */
public record IntegriteConsentementResponse(
        @Schema(example = "1") Long consentementId,
        @Schema(example = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08") String empreinteEnregistree,
        @Schema(example = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08") String empreinteRecalculee,
        @Schema(example = "true") boolean integre) {
}
