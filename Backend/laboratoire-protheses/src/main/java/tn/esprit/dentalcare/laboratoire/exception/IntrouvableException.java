package tn.esprit.dentalcare.laboratoire.exception;

/** Le laboratoire ou la commande n'existe pas : 404. */
public class IntrouvableException extends IllegalArgumentException {

    public IntrouvableException(String message) {
        super(message);
    }
}
