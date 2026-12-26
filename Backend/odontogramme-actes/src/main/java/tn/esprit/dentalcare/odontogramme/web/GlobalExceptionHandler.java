package tn.esprit.dentalcare.odontogramme.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tn.esprit.dentalcare.odontogramme.dto.ApiError;
import tn.esprit.dentalcare.odontogramme.dto.ApiError.ChampInvalide;
import tn.esprit.dentalcare.odontogramme.service.BusinessRuleException;
import tn.esprit.dentalcare.odontogramme.service.InvalidFieldException;
import tn.esprit.dentalcare.odontogramme.service.ResourceNotFoundException;
import tn.esprit.dentalcare.odontogramme.service.ServiceIndisponibleException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Turns every exception into the same JSON body (ApiError) with the right HTTP code:
 * 400 invalid input, 404 not found, 405 method not allowed, 409 business rule,
 * 503 when a service needed for the decision is down.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> notFound(ResourceNotFoundException ex, HttpServletRequest req) {
        return erreur(HttpStatus.NOT_FOUND, ex.getMessage(), req, null);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiError> businessRule(BusinessRuleException ex, HttpServletRequest req) {
        return erreur(HttpStatus.CONFLICT, ex.getMessage(), req, null);
    }

    @ExceptionHandler(ServiceIndisponibleException.class)
    public ResponseEntity<ApiError> serviceIndisponible(ServiceIndisponibleException ex, HttpServletRequest req) {
        return erreur(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), req, null);
    }

    @ExceptionHandler(InvalidFieldException.class)
    public ResponseEntity<ApiError> invalidField(InvalidFieldException ex, HttpServletRequest req) {
        return erreur(HttpStatus.BAD_REQUEST, ex.getMessage(), req,
                List.of(new ChampInvalide(ex.getField(), ex.getMessage())));
    }

    /** @Valid failed on a request body: list every invalid field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<ChampInvalide> champs = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> new ChampInvalide(f.getField(), f.getDefaultMessage()))
                .toList();
        return erreur(HttpStatus.BAD_REQUEST, "Requête invalide : " + champs.size() + " champ(s) en erreur", req, champs);
    }

    /** Malformed JSON, unknown enum value (typeActe, etatCorrige) or bad date format. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return erreur(HttpStatus.BAD_REQUEST, "Corps JSON invalide : vérifiez la syntaxe, les valeurs des listes "
                + "(typeActe, etatCorrige) et le format des dates (2026-11-30T10:30:00)", req, null);
    }

    /** Path or query parameter of the wrong type, for example /dents/abc or ?date=hier. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> typeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        String message = "Valeur invalide pour " + ex.getName() + " : " + ex.getValue();
        return erreur(HttpStatus.BAD_REQUEST, message, req, List.of(new ChampInvalide(ex.getName(), message)));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> missingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        String message = "Paramètre obligatoire manquant : " + ex.getParameterName();
        return erreur(HttpStatus.BAD_REQUEST, message, req,
                List.of(new ChampInvalide(ex.getParameterName(), message)));
    }

    /** PUT, PATCH or DELETE on acts and events: refused on purpose (append-only history). */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> methodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return erreur(HttpStatus.METHOD_NOT_ALLOWED, "Méthode " + ex.getMethod() + " non autorisée ici. "
                + "L'historique dentaire est en ajout seul : une erreur se corrige par un nouvel événement "
                + "(POST /api/odontogrammes/{patientId}/dents/{n}/corrections).", req, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> noResource(NoResourceFoundException ex, HttpServletRequest req) {
        return erreur(HttpStatus.NOT_FOUND, "Ressource introuvable : " + req.getRequestURI(), req, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception ex, HttpServletRequest req) {
        log.error("Erreur inattendue sur {}", req.getRequestURI(), ex);
        return erreur(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne du service", req, null);
    }

    private ResponseEntity<ApiError> erreur(HttpStatus status, String message, HttpServletRequest req,
                                            List<ChampInvalide> champs) {
        ApiError body = new ApiError(LocalDateTime.now().toString(), status.value(), status.getReasonPhrase(),
                message, req.getRequestURI(), champs == null ? List.of() : champs);
        return ResponseEntity.status(status).body(body);
    }
}
