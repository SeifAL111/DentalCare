package tn.esprit.dentalcare.agendaclinique.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;
import java.util.List;

/** Copie locale du contrat JSON publié par plan-traitement (aucun code partagé entre services). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PlanEvent(
        String type,
        Long planId,
        String patientId,
        String statutPlan,
        Long etapeId,
        String acteCode,
        Integer dent,
        List<String> actesPlanifies,
        LocalDateTime date,
        List<EtapePlanifiee> etapesPlanifiees,
        Boolean reserverSeances) {

    public static final String PLAN_ACCEPTE = "plan.accepte";
    public static final String ETAPE_REALISEE = "plan.etape.realisee";
    public static final String PLAN_ABANDONNE = "plan.abandonne";

    public static final String ACCEPTATION_ANNULEE = "plan.acceptation.annulee";

    /** Absent des messages envoyés avant l'ajout de ce champ. {@code delaiJours} : cicatrisation après l'acte. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EtapePlanifiee(Long etapeId, String acteCode, Integer dent, Integer delaiJours) {

        public EtapePlanifiee(Long etapeId, String acteCode) {
            this(etapeId, acteCode, null, null);
        }
    }
}
