package tn.esprit.dentalcare.agendaclinique.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tn.esprit.dentalcare.agendaclinique.domain.Fauteuil;

public final class FauteuilDtos {

    private FauteuilDtos() {
    }

    public record FauteuilRequest(
            @Schema(example = "F1") @NotBlank @Size(max = 20) String numero,
            @Schema(example = "Salle 1") @NotBlank @Size(max = 50) String salle) {
    }

    public record FauteuilResponse(
            @Schema(example = "1") Long id,
            @Schema(example = "F1") String numero,
            @Schema(example = "Salle 1") String salle,
            @Schema(example = "true") boolean actif) {

        public static FauteuilResponse from(Fauteuil f) {
            return new FauteuilResponse(f.getId(), f.getNumero(), f.getSalle(), f.isActif());
        }
    }
}
