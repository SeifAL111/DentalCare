package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;

import java.util.List;

@Schema(description = "Historique complet d'une dent, du plus ancien au plus récent")
public record HistoriqueDentResponse(
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "46") Integer dent,
        @Schema(description = "État actuel, résultat du rejeu des événements", example = "OBTUREE") EtatDent etatActuel,
        List<EvenementResponse> evenements
) {
}
