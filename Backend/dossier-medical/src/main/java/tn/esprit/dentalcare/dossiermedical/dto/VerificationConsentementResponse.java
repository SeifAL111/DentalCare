package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.TypeActe;

import java.time.LocalDate;

/**
 * Réponse à « puis-je réaliser cet acte ? » du point de vue du consentement.
 * autorise est faux seulement si l'acte est invasif et qu'aucun consentement valide n'existe.
 */
public record VerificationConsentementResponse(
        @Schema(example = "1") Long dossierId,
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "IMPLANT") TypeActe acte,
        @Schema(example = "true") boolean acteInvasif,
        @Schema(example = "true") boolean consentementValide,
        @Schema(example = "true") boolean autorise,
        @Schema(example = "1") Long consentementId,
        @Schema(example = "2027-12-28") LocalDate expireLe,
        @Schema(example = "Consentement valide") String message) {
}
