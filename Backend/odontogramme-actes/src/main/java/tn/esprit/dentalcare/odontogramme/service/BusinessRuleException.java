package tn.esprit.dentalcare.odontogramme.service;

/**
 * The request is valid but conflicts with the current state of the tooth
 * (for example a filling on a missing tooth). Returned as HTTP 409.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
