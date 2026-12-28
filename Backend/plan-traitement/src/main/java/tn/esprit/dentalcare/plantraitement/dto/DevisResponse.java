package tn.esprit.dentalcare.plantraitement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import tn.esprit.dentalcare.plantraitement.domain.Devis;
import tn.esprit.dentalcare.plantraitement.domain.OrigineAccord;

public record DevisResponse(
        Long id,
        Long planId,
        BigDecimal montantTotal,
        LocalDate accepteLe,
        @Schema(description = "Compte qui a accepté, ou qui a enregistré l'accord (lu dans le token)", example = "patient-ahmed")
        String acceptePar,
        @Schema(description = "PATIENT : avec son compte. CLINIQUE : accord donné à la clinique, enregistré par l'équipe")
        OrigineAccord accord
) {
    public static DevisResponse from(Devis devis) {
        return new DevisResponse(
                devis.getId(),
                devis.getPlan().getId(),
                devis.getMontantTotal(),
                devis.getAccepteLe(),
                devis.getAcceptePar(),
                devis.getAccord()
        );
    }
}
