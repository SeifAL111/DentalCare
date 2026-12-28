package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.Antecedent;
import tn.esprit.dentalcare.dossiermedical.domain.FacteurRisque;
import tn.esprit.dentalcare.dossiermedical.domain.TypeAntecedent;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record AntecedentResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "1") Long dossierId,
        @Schema(example = "TRAITEMENT_EN_COURS") TypeAntecedent type,
        @Schema(example = "Apixaban 5 mg, deux fois par jour (fibrillation atriale)") String description,
        @Schema(example = "ANTICOAGULANT") FacteurRisque facteurRisque,
        @Schema(example = "2024-03-01") LocalDate dateDebut,
        @Schema(example = "true") boolean actif,
        @Schema(example = "2026-12-28T10:15:00") LocalDateTime creeLe) {

    public static AntecedentResponse from(Antecedent a) {
        return new AntecedentResponse(
                a.getId(),
                a.getDossier().getId(),
                a.getType(),
                a.getDescription(),
                a.getFacteurRisque(),
                a.getDateDebut(),
                a.isActif(),
                a.getCreeLe());
    }
}
