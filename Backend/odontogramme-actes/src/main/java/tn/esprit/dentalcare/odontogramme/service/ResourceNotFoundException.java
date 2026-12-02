package tn.esprit.dentalcare.odontogramme.service;

/** The requested act or prescription does not exist. Returned as HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
