package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.NiveauGlobal;
import tn.esprit.dentalcare.dossiermedical.domain.StatutAllergies;
import tn.esprit.dentalcare.dossiermedical.domain.TypeActe;
import tn.esprit.dentalcare.dossiermedical.service.FacteurIdentifie;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Réponse lue par le Suivi Post-opératoire : protocoleRenforce lui dit d'appliquer le protocole renforcé.
 * acte est null quand l'évaluation porte sur tous les actes.
 */
public record FacteursRisqueResponse(
        @Schema(example = "1") Long dossierId,
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "IMPLANT") TypeActe acte,
        @Schema(example = "ORANGE") NiveauGlobal niveauGlobal,
        @Schema(example = "true") boolean protocoleRenforce,
        List<FacteurIdentifie> facteurs,
        @Schema(example = "[\"Pénicilline\"]") List<String> allergiesGraves,
        @Schema(example = "RENSEIGNEES") StatutAllergies statutAllergies,
        @Schema(example = "2026-12-28T10:15:00") LocalDateTime evalueLe) {
}
