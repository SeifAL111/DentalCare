package tn.esprit.dentalcare.odontogramme.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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
import tn.esprit.dentalcare.odontogramme.dto.CorrectionRequest;
import tn.esprit.dentalcare.odontogramme.dto.EvenementResponse;
import tn.esprit.dentalcare.odontogramme.dto.HistoriqueDentResponse;
import tn.esprit.dentalcare.odontogramme.dto.OdontogrammeResponse;
import tn.esprit.dentalcare.odontogramme.service.OdontogrammeService;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/odontogrammes")
@Tag(name = "Odontogramme", description = """
        État de la bouche d'un patient, recalculé à partir des événements de chaque dent.

        L'état d'une dent n'est jamais stocké ni écrasé : il est reconstruit en rejouant ses événements \
        dans l'ordre (date, puis id). Une dent sans événement est SAINE. Pour connaître l'état à une \
        date passée, on rejoue seulement les événements jusqu'à cette date.

        **Pas de PUT ni de DELETE** : l'historique est en ajout seul. Une erreur se corrige par un \
        événement CORRECTION, l'ancien événement reste visible.""")
public class OdontogrammeController {

    private final OdontogrammeService odontogrammeService;

    public OdontogrammeController(OdontogrammeService odontogrammeService) {
        this.odontogrammeService = odontogrammeService;
    }

    @GetMapping("/{patientId}")
    @Operation(summary = "État des 32 dents, maintenant ou à une date passée",
            description = "Sans date : état actuel. Avec date (AAAA-MM-JJ) : état à la fin de ce jour. "
                    + "Exemple de démo : patient-ahmed le 2026-09-15 (46 CARIEE), puis sans date (46 OBTUREE).")
    @ApiResponse(responseCode = "200", description = "Odontogramme")
    @ApiResponse(responseCode = "400", description = "Date au mauvais format",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public OdontogrammeResponse odontogramme(
            @Parameter(example = "patient-ahmed") @PathVariable String patientId,
            @Parameter(description = "Date (AAAA-MM-JJ). Vide = maintenant.", example = "2026-09-15")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return odontogrammeService.odontogramme(patientId, date);
    }

    @GetMapping("/{patientId}/dents/{n}/historique")
    @Operation(summary = "Historique d'une dent",
            description = "Tous les événements de la dent, du plus ancien au plus récent, et son état actuel.")
    @ApiResponse(responseCode = "200", description = "Historique de la dent")
    @ApiResponse(responseCode = "400", description = "Numéro FDI invalide",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public HistoriqueDentResponse historique(
            @Parameter(example = "patient-ahmed") @PathVariable String patientId,
            @Parameter(description = "Numéro FDI", example = "46") @PathVariable Integer n) {
        return odontogrammeService.historique(patientId, n);
    }

    @PostMapping("/{patientId}/dents/{n}/corrections")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Corriger l'état d'une dent (nouvel événement)",
            description = "Ajoute un événement CORRECTION qui donne le bon état. "
                    + "Rien n'est modifié ni supprimé : l'erreur et sa correction restent dans l'historique.")
    @ApiResponse(responseCode = "201", description = "Événement CORRECTION créé")
    @ApiResponse(responseCode = "400", description = "Numéro FDI ou champ invalide",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "La dent est déjà dans cet état",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public EvenementResponse corriger(
            @Parameter(example = "patient-ahmed") @PathVariable String patientId,
            @Parameter(description = "Numéro FDI", example = "47") @PathVariable Integer n,
            @Valid @RequestBody CorrectionRequest requete) {
        return odontogrammeService.corriger(patientId, n, requete);
    }
}
