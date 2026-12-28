package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.Allergie;
import tn.esprit.dentalcare.dossiermedical.domain.CategorieAllergie;
import tn.esprit.dentalcare.dossiermedical.domain.FamilleMedicament;
import tn.esprit.dentalcare.dossiermedical.domain.Severite;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * famillesReconnues montre au praticien comment le service a compris la substance saisie
 * (ex. « Pénicilline » → PENICILLINES). Vide si la substance est absente du référentiel.
 */
public record AllergieResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "1") Long dossierId,
        @Schema(example = "Pénicilline") String substance,
        @Schema(example = "MEDICAMENT") CategorieAllergie categorie,
        @Schema(example = "ANAPHYLAXIE") Severite severite,
        @Schema(example = "Œdème de Quincke après une prise d'amoxicilline en 2019") String reaction,
        @Schema(example = "2019-06-12") LocalDate declareeLe,
        @Schema(example = "2026-12-28T10:15:00") LocalDateTime creeLe,
        @Schema(example = "[\"PENICILLINES\"]") Set<FamilleMedicament> famillesReconnues) {

    public static AllergieResponse from(Allergie a) {
        return new AllergieResponse(
                a.getId(),
                a.getDossier().getId(),
                a.getSubstance(),
                a.getCategorie(),
                a.getSeverite(),
                a.getReaction(),
                a.getDeclareeLe(),
                a.getCreeLe(),
                FamilleMedicament.detecter(a.getSubstance()));
    }
}
