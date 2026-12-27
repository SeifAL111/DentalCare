package tn.esprit.dentalcare.coordination.web;

/** L'agent n'a pas pu lire la note avec certitude : traduite en 422 par ApiExceptionHandler. */
public class NoteIncompriseException extends RuntimeException {

    public NoteIncompriseException() {
        super("L'agent n'a pas compris la note avec certitude. Écrivez l'acte et le numéro de chaque dent, "
                + "ou créez le plan à la main.");
    }
}
