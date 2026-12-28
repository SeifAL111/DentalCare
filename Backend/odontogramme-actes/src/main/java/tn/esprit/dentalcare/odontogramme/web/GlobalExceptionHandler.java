package tn.esprit.dentalcare.odontogramme.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tn.esprit.dentalcare.odontogramme.service.BusinessRuleException;
import tn.esprit.dentalcare.odontogramme.service.InvalidFieldException;
import tn.esprit.dentalcare.odontogramme.service.ResourceNotFoundException;
import tn.esprit.dentalcare.odontogramme.service.ServiceIndisponibleException;

import java.net.URI;
import java.util.List;

/**
 * Turns every exception into a Problem Details body (RFC 9457, application/problem+json) with the right HTTP code:
 * 400 invalid input, 404 not found, 405 method not allowed, 409 business rule,
 * 503 when a service needed for the decision is down.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(ResourceNotFoundException ex, HttpServletRequest req) {
        return erreur(HttpStatus.NOT_FOUND, ex.getMessage(), req, null);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ProblemDetail> businessRule(BusinessRuleException ex, HttpServletRequest req) {
        return erreur(HttpStatus.CONFLICT, ex.getMessage(), req, null);
    }

    @ExceptionHandler(ServiceIndisponibleException.class)
    public ResponseEntity<ProblemDetail> serviceIndisponible(ServiceIndisponibleException ex, HttpServletRequest req) {
        return erreur(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), req, null);
    }

    @ExceptionHandler(InvalidFieldException.class)
    public ResponseEntity<ProblemDetail> invalidField(InvalidFieldException ex, HttpServletRequest req) {
        return erreur(HttpStatus.BAD_REQUEST, ex.getMessage(), req,
                List.of(new ChampInvalide(ex.getField(), ex.getMessage())));
    }

    /** @Valid failed on a request body: list every invalid field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<ChampInvalide> champs = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> new ChampInvalide(f.getField(), f.getDefaultMessage()))
                .toList();
        return erreur(HttpStatus.BAD_REQUEST, "Requête invalide : " + champs.size() + " champ(s) en erreur", req, champs);
    }

    /** Malformed JSON, unknown enum value (typeActe, etatCorrige) or bad date format. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> unreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return erreur(HttpStatus.BAD_REQUEST, "Corps JSON invalide : vérifiez la syntaxe, les valeurs des listes "
                + "(typeActe, etatCorrige) et le format des dates (2026-11-30T10:30:00)", req, null);
    }

    /** Path or query parameter of the wrong type, for example /dents/abc or ?date=hier. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> typeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        String message = "Valeur invalide pour " + ex.getName() + " : " + ex.getValue();
        return erreur(HttpStatus.BAD_REQUEST, message, req, List.of(new ChampInvalide(ex.getName(), message)));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> missingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        String message = "Paramètre obligatoire manquant : " + ex.getParameterName();
        return erreur(HttpStatus.BAD_REQUEST, message, req,
                List.of(new ChampInvalide(ex.getParameterName(), message)));
    }

    /** PUT, PATCH or DELETE on acts and events: refused on purpose (append-only history). */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> methodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return erreur(HttpStatus.METHOD_NOT_ALLOWED, "Méthode " + ex.getMethod() + " non autorisée ici. "
                + "L'historique dentaire est en ajout seul : une erreur se corrige par un nouvel événement "
                + "(POST /api/odontogrammes/{patientId}/dents/{n}/corrections).", req, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> noResource(NoResourceFoundException ex, HttpServletRequest req) {
        return erreur(HttpStatus.NOT_FOUND, "Ressource introuvable : " + req.getRequestURI(), req, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> unexpected(Exception ex, HttpServletRequest req) {
        // Spring MVC already knows the code of its own errors, for example 415 (body that is not JSON)
        if (ex instanceof ErrorResponse connue && connue.getStatusCode().is4xxClientError()) {
            HttpStatus status = HttpStatus.valueOf(connue.getStatusCode().value());
            return erreur(status, connue.getBody().getDetail(), req, null);
        }
        log.error("Erreur inattendue sur {}", req.getRequestURI(), ex);
        return erreur(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne du service", req, null);
    }

    /**
     * type, title, status, detail and instance are the standard fields. "message", "path" and "erreurs"
     * keep the names of the old format: the front end reads them.
     */
    private ResponseEntity<ProblemDetail> erreur(HttpStatus status, String detail, HttpServletRequest req,
                                                 List<ChampInvalide> champs) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setType(URI.create("about:blank")); // no dedicated page: the title and the code are enough
        body.setTitle(switch (status) {
            case BAD_REQUEST -> "Requête invalide";
            case NOT_FOUND -> "Ressource introuvable";
            case METHOD_NOT_ALLOWED -> "Méthode non autorisée";
            case CONFLICT -> "Conflit";
            case SERVICE_UNAVAILABLE -> "Service indisponible";
            case INTERNAL_SERVER_ERROR -> "Erreur interne";
            default -> status.getReasonPhrase();
        });
        body.setInstance(URI.create(req.getRequestURI()));
        body.setProperty("message", detail);
        body.setProperty("path", req.getRequestURI());
        body.setProperty("erreurs", champs == null ? List.of() : champs);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }

    /** One invalid field and the reason. */
    public record ChampInvalide(String champ, String message) {
    }
}
