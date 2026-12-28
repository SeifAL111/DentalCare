package tn.esprit.dentalcare.odontogramme.service;

/** Another service is needed to decide and cannot answer. Returned as HTTP 503. */
public class ServiceIndisponibleException extends RuntimeException {

    public ServiceIndisponibleException(String message) {
        super(message);
    }
}
