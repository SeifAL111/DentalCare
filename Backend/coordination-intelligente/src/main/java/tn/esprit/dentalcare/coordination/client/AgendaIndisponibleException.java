package tn.esprit.dentalcare.coordination.client;

/** L'agenda ne répond pas : traduite en 503 par ApiExceptionHandler. */
public class AgendaIndisponibleException extends RuntimeException {

    public AgendaIndisponibleException() {
        super("L'agenda est indisponible : la proposition reste en attente. Réessayez plus tard.");
    }
}
