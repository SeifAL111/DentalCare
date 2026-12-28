package tn.esprit.dentalcare.plantraitement.web;

import java.net.URI;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Toutes les erreurs du service au format Problem Details (RFC 9457, application/problem+json) :
 * type, title, status, detail, instance. ResponseEntityExceptionHandler couvre aussi les erreurs de Spring MVC.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** Règles métier du service : 400, 404 ou 409. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApi(ApiException ex, WebRequest request) {
        return handleExceptionInternal(ex, probleme(ex.getStatus(), ex.getMessage()),
                new HttpHeaders(), ex.getStatus(), request);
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

    /** JSON mal écrit, ou valeur du mauvais type dans le JSON. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex,
                probleme(HttpStatus.BAD_REQUEST, "Le JSON de la requête est absent ou illisible"), headers, status, request);
    }

    /** Valeur du mauvais type dans l'URL, par exemple /api/plans/abc. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex,
                probleme(HttpStatus.BAD_REQUEST, "Valeur invalide pour " + ex.getPropertyName() + " : " + ex.getValue()),
                headers, status, request);
    }

    /** Toutes les erreurs passent ici. « message » garde l'ancien champ, lu par les anciens clients. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (body instanceof ProblemDetail probleme) {
            probleme.setType(URI.create("about:blank")); // pas de page dédiée : le titre et le code suffisent
            probleme.setProperty("message", probleme.getDetail());
        }
        return super.createResponseEntity(body, headers, status, request);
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
