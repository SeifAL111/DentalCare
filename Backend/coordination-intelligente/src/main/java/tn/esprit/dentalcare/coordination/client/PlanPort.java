package tn.esprit.dentalcare.coordination.client;

import java.util.List;
import java.util.Set;

/** Ce que la coordination demande à plan-traitement. S'il ne répond pas : {@link PlanIndisponibleException}. */
public interface PlanPort {

    /** Un acte du catalogue, et sa dent (null pour un acte sur toute la bouche). */
    record Etape(String acteCode, Integer dent) {
    }

    Set<String> actesDuCatalogue();

    /** Crée un plan BROUILLON et renvoie son numéro, ou lance IllegalStateException si le plan est refusé. */
    Long creerBrouillon(String patientId, List<Etape> etapes);
}
