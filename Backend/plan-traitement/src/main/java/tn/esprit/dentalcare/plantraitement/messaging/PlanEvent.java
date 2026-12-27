package tn.esprit.dentalcare.plantraitement.messaging;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Message publié sur RabbitMQ (chapitre 7 — communication asynchrone).
 *
 * <p>Le même format JSON sert pour quatre faits métier :
 * <ul>
 *   <li>{@code plan.accepte} : le patient a accepté son plan de traitement ;</li>
 *   <li>{@code plan.etape.realisee} : le praticien a réalisé une étape du plan ;</li>
 *   <li>{@code plan.abandonne} : le plan est abandonné, ses étapes restantes ne se feront pas ;</li>
 *   <li>{@code plan.acceptation.annulee} : le laboratoire ou l'agenda a refusé, le plan n'est plus accepté.</li>
 * </ul>
 * {@code acteId} est l'acte de l'odontogramme à l'origine de l'étape réalisée, ou null si elle a été
 * marquée réalisée à la main. {@code reserverSeances} demande à l'agenda de réserver toutes les séances.
 *
 * <p>Les consommateurs (agenda-clinique, suivi-postoperatoire, laboratoire-protheses) ont leur propre copie de cette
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
        List<EtapePlanifiee> etapesPlanifiees,
        Long acteId,
        Boolean reserverSeances) {

    public static final String PLAN_ACCEPTE = "plan.accepte";
    public static final String ETAPE_REALISEE = "plan.etape.realisee";
    public static final String PLAN_ABANDONNE = "plan.abandonne";

    public static final String ACCEPTATION_ANNULEE = "plan.acceptation.annulee";

    /**
     * L'identifiant distingue deux étapes du même acte dans un plan. {@code delaiJours} : après cet acte, délai du
     * catalogue avant l'acte suivant sur la même dent.
     */
    public record EtapePlanifiee(Long etapeId, String acteCode, Integer dent, Integer delaiJours) {
    }
}
