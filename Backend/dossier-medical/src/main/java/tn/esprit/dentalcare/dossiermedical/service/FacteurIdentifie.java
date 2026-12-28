package tn.esprit.dentalcare.dossiermedical.service;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.FacteurRisque;
import tn.esprit.dentalcare.dossiermedical.domain.NiveauRisque;

/**
 * Un facteur de risque trouvé dans le dossier, relié à l'antécédent qui l'a déclenché.
 */
public record FacteurIdentifie(
        @Schema(example = "ANTICOAGULANT") FacteurRisque code,
        @Schema(example = "Traitement anticoagulant") String libelle,
        @Schema(example = "ELEVE") NiveauRisque niveau,
        @Schema(example = "Risque de saignement") String impact,
        @Schema(example = "1") Long antecedentId,
        @Schema(example = "Apixaban 5 mg, deux fois par jour (fibrillation atriale)") String description) {
}
