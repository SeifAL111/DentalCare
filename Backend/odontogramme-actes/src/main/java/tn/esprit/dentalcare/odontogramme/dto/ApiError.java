package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * JSON body of every error. Same fields as Agenda Clinique and Plan de Traitement
 * (timestamp, status, error, message), plus the request path and, for a 400,
 * the list of invalid fields.
 */
@Schema(description = "Erreur renvoyée par l'API")
public record ApiError(
        @Schema(example = "2026-12-04T10:30:00.123") String timestamp,
        @Schema(example = "409") int status,
        @Schema(example = "Conflict") String error,
        @Schema(example = "Acte IMPLANT impossible sur la dent 36 : son état actuel est SAINE. "
                + "Un implant se pose seulement sur une dent absente.") String message,
        @Schema(example = "/api/actes") String path,
        @Schema(description = "Champs invalides (seulement pour une erreur 400)") List<ChampInvalide> erreurs
) {
    @Schema(description = "Un champ invalide et la raison")
    public record ChampInvalide(
            @Schema(example = "dent") String champ,
            @Schema(example = "19 n'est pas un numéro FDI valide") String message) {
    }
}
