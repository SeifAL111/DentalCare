package tn.esprit.dentalcare.laboratoire.web;

import java.net.URI;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tn.esprit.dentalcare.laboratoire.exception.ConflitException;
import tn.esprit.dentalcare.laboratoire.exception.IntrouvableException;

/**
 * Toutes les erreurs du service au format Problem Details (RFC 9457, application/problem+json) :
 * type, title, status, detail, instance. ResponseEntityExceptionHandler couvre aussi les erreurs de Spring MVC.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(IntrouvableException.class)
    public ResponseEntity<Object> introuvable(IntrouvableException ex, WebRequest request) {
        return repondre(ex, HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(ConflitException.class)
    public ResponseEntity<Object> conflit(ConflitException ex, WebRequest request) {
        return repondre(ex, HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    /** Validation (@Valid) : tous les champs invalides, pas seulement le premier. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> erreurs = new TreeMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> erreurs.putIfAbsent(e.getField(), e.getDefaultMessage()));
        String detail = erreurs.entrySet().stream()
                .map(e -> e.getKey() + " : " + e.getValue())
                .collect(Collectors.joining(", "));
        ProblemDetail probleme = probleme(HttpStatus.BAD_REQUEST, detail);
        probleme.setProperty("erreurs", erreurs);
        return handleExceptionInternal(ex, probleme, headers, status, request);
    }

    /** Paramètre d'URL invalide, par exemple un motif de retouche vide. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = ex.getAllErrors().stream().map(MessageSourceResolvable::getDefaultMessage)
                .collect(Collectors.joining(", "));
        return repondre(ex, HttpStatus.BAD_REQUEST, detail, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return repondre(ex, HttpStatus.BAD_REQUEST, "Paramètre obligatoire manquant : " + ex.getParameterName(), request);
    }

    /** JSON mal écrit, ou valeur du mauvais type dans le JSON. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return repondre(ex, HttpStatus.BAD_REQUEST,
                "Le JSON de la requête est absent ou illisible (dates : 2027-01-15)", request);
    }

    /** Valeur du mauvais type dans l'URL, par exemple /api/protheses/abc ou ?statut=FINI. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String nom = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
        return repondre(ex, HttpStatus.BAD_REQUEST, "Valeur invalide pour " + nom + " : " + ex.getValue(), request);
    }

    /** Toutes les erreurs passent ici. « erreur » garde l'ancien champ, lu par les anciens clients. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (body instanceof ProblemDetail probleme) {
            probleme.setType(URI.create("about:blank")); // pas de page dédiée : le titre et le code suffisent
            probleme.setProperty("erreur", probleme.getDetail());
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    private ResponseEntity<Object> repondre(Exception ex, HttpStatus status, String detail, WebRequest request) {
        return handleExceptionInternal(ex, probleme(status, detail), new HttpHeaders(), status, request);
    }

    private static ProblemDetail probleme(HttpStatus status, String detail) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(status, detail);
        probleme.setTitle(switch (status) {
            case BAD_REQUEST -> "Requête invalide";
            case NOT_FOUND -> "Ressource introuvable";
            case CONFLICT -> "Conflit";
            default -> status.getReasonPhrase();
        });
        return probleme;
    }
}
