package tn.esprit.dentalcare.plantraitement.messaging;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Message publié sur RabbitMQ (chapitre 7 — communication asynchrone).
 *
 * <p>Le même format JSON sert pour trois faits métier :
 * <ul>
 *   <li>{@code plan.accepte} : le patient a accepté son plan de traitement ;</li>
 *   <li>{@code plan.etape.realisee} : le praticien a réalisé une étape du plan ;</li>
 *   <li>{@code plan.abandonne} : le plan est abandonné, ses étapes restantes ne se feront pas.</li>
 * </ul>
 * Les consommateurs (agenda-clinique, suivi-postoperatoire) ont leur propre copie de cette
 * classe : aucun code n'est partagé entre les microservices, seul le contrat JSON l'est.
 */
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
        List<EtapePlanifiee> etapesPlanifiees) {

    public static final String PLAN_ACCEPTE = "plan.accepte";
    public static final String ETAPE_REALISEE = "plan.etape.realisee";
    public static final String PLAN_ABANDONNE = "plan.abandonne";

    /** L'identifiant distingue deux étapes du même acte dans un plan. */
    public record EtapePlanifiee(Long etapeId, String acteCode) {
    }
}
