package tn.esprit.dentalcare.laboratoire.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.laboratoire.domain.Laboratoire;

public record LaboratoireResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Laboratoire Sfax Prothèse") String nom,
        @Schema(example = "Route de Tunis, Sfax") String adresse,
        @Schema(example = "74222111") String telephone,
        @Schema(example = "contact@sfax-prothese.tn") String email,
        @Schema(example = "false") boolean suspendu,
        @Schema(example = "EN_SERVICE", allowableValues = {"EN_SERVICE", "SUSPENDU"}) String statut) {

    public static LaboratoireResponse from(Laboratoire l) {
        return new LaboratoireResponse(l.getId(), l.getNom(), l.getAdresse(), l.getTelephone(), l.getEmail(),
                !l.accepteDesCommandes(), l.getStatut());
    }
}
