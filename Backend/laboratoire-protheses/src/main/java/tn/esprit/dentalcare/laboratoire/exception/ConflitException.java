package tn.esprit.dentalcare.laboratoire.exception;

/** L'état actuel ne permet pas l'opération (transition interdite, laboratoire suspendu...) : 409. */
public class ConflitException extends IllegalStateException {

    public ConflitException(String message) {
        super(message);
    }
}
