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
import tn.esprit.dentalcare.odontogramme.dto.ActeRequest;
import tn.esprit.dentalcare.odontogramme.dto.ActeResponse;
import tn.esprit.dentalcare.odontogramme.dto.ApiError;
import tn.esprit.dentalcare.odontogramme.service.ActeService;

import java.util.List;

@RestController
@RequestMapping("/api/actes")
@Tag(name = "Actes cliniques", description = """
        Actes réalisés par le dentiste sur une dent (numérotation FDI).
        Chaque acte écrit un événement dans l'historique de la dent, dans la même transaction.

        **Pourquoi il n'y a ni PUT ni DELETE** : l'historique dentaire est un dossier médical, il est en \
        ajout seul (style event sourcing). Une erreur se corrige par un nouvel événement \
        (POST /api/odontogrammes/{patientId}/dents/{n}/corrections), donc tout l'historique reste traçable.""")
public class ActeController {

    private final ActeService acteService;

    public ActeController(ActeService acteService) {
        this.acteService = acteService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enregistrer un acte sur une dent",
            description = "Vérifie le numéro FDI (400), puis la compatibilité avec l'état actuel de la dent (409), "
                    + "enregistre l'acte et l'événement qui en découle.")
    @ApiResponse(responseCode = "201", description = "Acte et événement créés")
    @ApiResponse(responseCode = "400", description = "Champ invalide ou numéro FDI invalide",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Acte incompatible avec l'état de la dent, "
            + "ou daté avant le dernier événement de la dent",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ActeResponse creer(@Valid @RequestBody ActeRequest requete) {
        return acteService.creer(requete);
    }

    @GetMapping("/recents")
    @Operation(summary = "Derniers actes de la clinique", description = "Les 50 derniers actes, tous patients, sans leur événement.")
    public List<ActeResponse> recents() {
        return acteService.recents();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lire un acte", description = "Renvoie l'acte et l'événement qu'il a créé.")
    @ApiResponse(responseCode = "200", description = "Acte trouvé")
    @ApiResponse(responseCode = "404", description = "Acte introuvable",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ActeResponse lire(@Parameter(example = "1") @PathVariable Long id) {
        return acteService.lire(id);
    }

    @GetMapping
    @Operation(summary = "Actes d'un patient", description = "Du plus récent au plus ancien. "
            + "Liste vide si le patient n'a aucun acte.")
    @ApiResponse(responseCode = "200", description = "Liste des actes")
    @ApiResponse(responseCode = "400", description = "patientId manquant",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<ActeResponse> parPatient(@Parameter(example = "patient-ahmed") @RequestParam String patientId) {
        return acteService.parPatient(patientId);
    }
}
