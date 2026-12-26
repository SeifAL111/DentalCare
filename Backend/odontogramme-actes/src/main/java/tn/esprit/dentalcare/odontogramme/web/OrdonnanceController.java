package tn.esprit.dentalcare.odontogramme.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.odontogramme.dto.ApiError;
import tn.esprit.dentalcare.odontogramme.dto.OrdonnanceRequest;
import tn.esprit.dentalcare.odontogramme.dto.OrdonnanceResponse;
import tn.esprit.dentalcare.odontogramme.service.OrdonnanceService;

import java.util.List;

@RestController
@RequestMapping("/api/ordonnances")
@Tag(name = "Ordonnances", description = """
        Ordonnances rédigées par le dentiste (médicament, posologie, durée).
        Plus tard : réservé au rôle DENTISTE (Keycloak, S8) et contrôle des contre-indications \
        auprès du Dossier Médical avant l'enregistrement (OpenFeign, S6).
        Une ordonnance est un document médical : pas de modification ni de suppression.""")
public class OrdonnanceController {

    private final OrdonnanceService ordonnanceService;

    public OrdonnanceController(OrdonnanceService ordonnanceService) {
        this.ordonnanceService = ordonnanceService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer une ordonnance")
    @ApiResponse(responseCode = "201", description = "Ordonnance créée")
    @ApiResponse(responseCode = "400", description = "Champ invalide ou ordonnance sans ligne",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Médicament contre-indiqué ou patient sans dossier médical",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "503", description = "Dossier Médical indisponible : allergies non vérifiables",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public OrdonnanceResponse creer(@Valid @RequestBody OrdonnanceRequest requete) {
        return ordonnanceService.creer(requete);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lire une ordonnance")
    @ApiResponse(responseCode = "200", description = "Ordonnance trouvée")
    @ApiResponse(responseCode = "404", description = "Ordonnance introuvable",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public OrdonnanceResponse lire(@Parameter(example = "1") @PathVariable Long id) {
        return ordonnanceService.lire(id);
    }

    @GetMapping
    @Operation(summary = "Ordonnances d'un patient", description = "De la plus récente à la plus ancienne.")
    @ApiResponse(responseCode = "200", description = "Liste des ordonnances")
    @ApiResponse(responseCode = "400", description = "patientId manquant",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<OrdonnanceResponse> parPatient(@Parameter(example = "patient-ahmed") @RequestParam String patientId) {
        return ordonnanceService.parPatient(patientId);
    }
}
