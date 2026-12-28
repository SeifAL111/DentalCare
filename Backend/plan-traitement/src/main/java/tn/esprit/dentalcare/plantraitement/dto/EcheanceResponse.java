package tn.esprit.dentalcare.plantraitement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import tn.esprit.dentalcare.plantraitement.domain.Echeance;
import tn.esprit.dentalcare.plantraitement.domain.StatutPlan;

public record EcheanceResponse(
        Long id,
        BigDecimal montant,
        LocalDate dateLimite,
        boolean reglee,
        StatutEcheance statut
) {
    public static EcheanceResponse from(Echeance echeance) {
        return new EcheanceResponse(
                echeance.getId(),
                echeance.getMontant(),
                echeance.getDateLimite(),
                echeance.isReglee(),
                statut(echeance)
        );
    }

    private static StatutEcheance statut(Echeance echeance) {
        if (echeance.isReglee()) {
            return StatutEcheance.REGLEE;
        }
        return echeance.getPlan().getStatut() == StatutPlan.ABANDONNE ? StatutEcheance.ANNULEE : StatutEcheance.A_REGLER;
    }
}
