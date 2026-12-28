package tn.esprit.dentalcare.laboratoire.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import tn.esprit.dentalcare.laboratoire.domain.Retouche;

public record RetoucheResponse(
        @Schema(example = "3") Long id,
        @Schema(example = "Occlusion trop haute") String motif,
        @Schema(example = "2026-12-28") LocalDate dateDemandeRetouche,
        CommandeResponse commandeProthese) {

    public static RetoucheResponse from(Retouche r) {
        return new RetoucheResponse(r.getId(), r.getMotif(), r.getDateDemandeRetouche(),
                CommandeResponse.from(r.getCommandeProthese()));
    }
}
