package tn.esprit.dentalcare.odontogramme.service;

/**
 * A field has a wrong value that annotations cannot check (for example a tooth
 * number outside the FDI numbering). Returned as HTTP 400 with the field name.
 */
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
