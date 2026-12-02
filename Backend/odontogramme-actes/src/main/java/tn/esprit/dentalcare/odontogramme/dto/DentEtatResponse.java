package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;

import java.time.LocalDateTime;

@Schema(description = "État d'une dent, reconstruit à partir de ses événements")
public record DentEtatResponse(
        @Schema(example = "46") Integer dent,
        @Schema(example = "OBTUREE") EtatDent etat,
        @Schema(description = "Date du dernier événement pris en compte (vide si aucun : dent saine)",
                example = "2026-09-24T10:00:00") LocalDateTime derniereModification
) {
}
