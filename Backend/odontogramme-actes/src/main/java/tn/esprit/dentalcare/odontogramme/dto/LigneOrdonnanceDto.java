package tn.esprit.dentalcare.odontogramme.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tn.esprit.dentalcare.odontogramme.domain.LigneOrdonnance;

@Schema(description = "Une ligne d'ordonnance")
public record LigneOrdonnanceDto(

        @Schema(example = "Paracétamol 1 g")
        @NotBlank(message = "medicament est obligatoire")
        @Size(max = 100, message = "medicament : 100 caractères maximum")
        String medicament,

        @Schema(example = "1 comprimé toutes les 6 heures si douleur")
        @NotBlank(message = "posologie est obligatoire")
        @Size(max = 255, message = "posologie : 255 caractères maximum")
        String posologie,

        @Schema(example = "3 jours")
        @NotBlank(message = "duree est obligatoire")
        @Size(max = 100, message = "duree : 100 caractères maximum")
        String duree
) {
    public static LigneOrdonnanceDto from(LigneOrdonnance ligne) {
        return new LigneOrdonnanceDto(ligne.getMedicament(), ligne.getPosologie(), ligne.getDuree());
    }

    public LigneOrdonnance toEntity() {
        return new LigneOrdonnance(medicament, posologie, duree);
    }
}
