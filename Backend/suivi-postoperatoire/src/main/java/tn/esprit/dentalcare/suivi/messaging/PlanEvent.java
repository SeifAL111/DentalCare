package tn.esprit.dentalcare.suivi.messaging;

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
        Long acteId) {
}
