package tn.esprit.dentalcare.suivi.exception;

import java.net.URI;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Toutes les erreurs du service au format Problem Details (RFC 9457, application/problem+json) :
 * type, title, status, detail, instance. ResponseEntityExceptionHandler couvre aussi les erreurs de Spring MVC
 * (404, 405, mauvais type dans l'URL), qui devenaient avant des erreurs 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Object> introuvable(ResourceNotFoundException ex, WebRequest request) {
        return repondre(ex, HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Object> conflit(ConflictException ex, WebRequest request) {
        return repondre(ex, HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Object> requeteInvalide(BadRequestException ex, WebRequest request) {
        return repondre(ex, HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    /** @PreAuthorize a refusé : sans ce cas, le refus deviendrait une erreur 500 ci-dessous. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> accesRefuse(AccessDeniedException ex, WebRequest request) {
        return repondre(ex, HttpStatus.FORBIDDEN, "Accès refusé : le rôle admin est nécessaire", request);
    }

    /** Le texte de l'exception peut montrer une requête SQL ou une classe : il va dans le journal, pas au client. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> erreurImprevue(Exception ex, WebRequest request) {
        log.error("Erreur imprévue sur {}", request.getDescription(false), ex);
        return repondre(ex, HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur interne est survenue. Le détail est dans le journal du service.", request);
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

    /** Valeur du mauvais type dans l'URL, par exemple /api/protocoles/abc. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String nom = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
        return handleExceptionInternal(ex,
                probleme(HttpStatus.BAD_REQUEST, "Valeur invalide pour " + nom + " : " + ex.getValue()),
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

    private ResponseEntity<Object> repondre(Exception ex, HttpStatus status, String detail, WebRequest request) {
        return handleExceptionInternal(ex, probleme(status, detail), new HttpHeaders(), status, request);
    }

    private static ProblemDetail probleme(HttpStatus status, String detail) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(status, detail);
        probleme.setTitle(switch (status) {
            case BAD_REQUEST -> "Requête invalide";
            case NOT_FOUND -> "Ressource introuvable";
            case CONFLICT -> "Conflit";
            case FORBIDDEN -> "Accès refusé";
            case INTERNAL_SERVER_ERROR -> "Erreur interne";
            default -> status.getReasonPhrase();
        });
        return probleme;
    }
}
