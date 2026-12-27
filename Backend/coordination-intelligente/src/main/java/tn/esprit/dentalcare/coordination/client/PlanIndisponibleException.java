package tn.esprit.dentalcare.coordination.client;

/** plan-traitement ne répond pas : traduite en 503 par ApiExceptionHandler. */
public class PlanIndisponibleException extends RuntimeException {

    public PlanIndisponibleException() {
        super("Le service des plans de traitement est indisponible. Réessayez plus tard.");
    }
}
