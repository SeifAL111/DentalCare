package tn.esprit.dentalcare.plantraitement.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tn.esprit.dentalcare.plantraitement.domain.Echeance;
import tn.esprit.dentalcare.plantraitement.domain.PlanTraitement;
import tn.esprit.dentalcare.plantraitement.domain.StatutPlan;

/** Un plan abandonné annule ce qui reste à régler, jamais ce qui est déjà payé. */
class EcheanceResponseTest {

    @ParameterizedTest
    @CsvSource({
            "ACCEPTE,   false, A_REGLER",
            "ACCEPTE,   true,  REGLEE",
            "TERMINE,   false, A_REGLER",
            "ABANDONNE, false, ANNULEE",
            "ABANDONNE, true,  REGLEE"})
    void statutSelonLePlanEtLePaiement(StatutPlan statutPlan, boolean reglee, StatutEcheance attendu) {
        PlanTraitement plan = new PlanTraitement();
        plan.setStatut(statutPlan);
        Echeance echeance = new Echeance();
        echeance.setPlan(plan);
        echeance.setReglee(reglee);

        EcheanceResponse reponse = EcheanceResponse.from(echeance);

        assertEquals(attendu, reponse.statut());
        assertEquals(reglee, reponse.reglee());
    }
}
