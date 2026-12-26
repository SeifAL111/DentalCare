package tn.esprit.dentalcare.laboratoire.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** Copie locale du contrat JSON publié par plan-traitement : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PlanEvent(String type, Long planId, String patientId, List<EtapePlanifiee> etapesPlanifiees) {

    public static final String PLAN_ACCEPTE = "plan.accepte";
    public static final String PLAN_ABANDONNE = "plan.abandonne";
    public static final String ACCEPTATION_ANNULEE = "plan.acceptation.annulee";

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EtapePlanifiee(Long etapeId, String acteCode, Integer dent) {
    }
}
