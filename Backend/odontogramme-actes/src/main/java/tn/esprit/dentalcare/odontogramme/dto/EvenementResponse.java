package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;
import tn.esprit.dentalcare.odontogramme.domain.EvenementDentaire;
import tn.esprit.dentalcare.odontogramme.domain.TypeEvenement;

import java.time.LocalDateTime;

@Schema(description = "Un événement de l'historique d'une dent (jamais modifié ni supprimé)")
public record EvenementResponse(
        @Schema(example = "12") Long id,
        @Schema(example = "36") Integer dent,
        @Schema(example = "DEVITALISATION") TypeEvenement type,
        @Schema(description = "État de la dent juste après cet événement", example = "OBTUREE") EtatDent etatResultant,
        @Schema(example = "2026-11-30T10:30:00") LocalDateTime date,
        @Schema(description = "Acte à l'origine de l'événement (vide pour une correction)", example = "7") Long acteId,
        @Schema(example = "Acte DEVITALISATION") String commentaire
) {
    public static EvenementResponse from(EvenementDentaire e) {
        return new EvenementResponse(e.getId(), e.getDent(), e.getType(), e.getEtatResultant(),
                e.getDate(), e.getActeId(), e.getCommentaire());
    }
}
