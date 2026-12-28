package tn.esprit.dentalcare.agendaclinique.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.agendaclinique.dto.FauteuilDtos.FauteuilRequest;
import tn.esprit.dentalcare.agendaclinique.dto.FauteuilDtos.FauteuilResponse;
import tn.esprit.dentalcare.agendaclinique.service.FauteuilService;

@RestController
@RequestMapping("/api/fauteuils")
@Tag(name = "Fauteuils", description = "Fauteuils dentaires et salles")
public class FauteuilController {

    private final FauteuilService service;

    public FauteuilController(FauteuilService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les fauteuils")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucun fauteuil")
    public List<FauteuilResponse> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un fauteuil")
    @ApiResponse(responseCode = "200", description = "Fauteuil trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Fauteuil introuvable")
    public FauteuilResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un fauteuil")
    @ApiResponse(responseCode = "201", description = "Fauteuil créé, en service")
    @ApiResponse(responseCode = "400", description = "Numéro ou salle absent ou trop long")
    @ApiResponse(responseCode = "409", description = "Un fauteuil porte déjà ce numéro")
    public FauteuilResponse creer(@Valid @RequestBody FauteuilRequest request) {
        return service.creer(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier le numéro ou la salle d'un fauteuil",
            description = "Les rendez-vous du fauteuil sont gardés.")
    @ApiResponse(responseCode = "200", description = "Fauteuil modifié")
    @ApiResponse(responseCode = "400", description = "Numéro ou salle absent ou trop long")
    @ApiResponse(responseCode = "404", description = "Fauteuil introuvable")
    @ApiResponse(responseCode = "409", description = "Un autre fauteuil porte déjà ce numéro")
    public FauteuilResponse modifier(@PathVariable Long id, @Valid @RequestBody FauteuilRequest request) {
        return service.modifier(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un fauteuil sans rendez-vous (admin)",
            description = "Un fauteuil déjà utilisé garde son historique : il se met hors service, il ne se supprime pas.")
    @ApiResponse(responseCode = "204", description = "Fauteuil supprimé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "403", description = "Réservé au rôle admin")
    @ApiResponse(responseCode = "404", description = "Fauteuil introuvable")
    @ApiResponse(responseCode = "409", description = "Le fauteuil a des rendez-vous")
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }

    @PatchMapping("/{id}/hors-service")
    @Operation(summary = "Mettre un fauteuil hors service",
            description = "Plus de nouvelle réservation, les rendez-vous existants restent.")
    @ApiResponse(responseCode = "200", description = "Fauteuil hors service")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Fauteuil introuvable")
    public FauteuilResponse horsService(@PathVariable Long id) {
        return service.changerEtat(id, false);
    }

    @PatchMapping("/{id}/en-service")
    @Operation(summary = "Remettre un fauteuil en service")
    @ApiResponse(responseCode = "200", description = "Fauteuil en service")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Fauteuil introuvable")
    public FauteuilResponse enService(@PathVariable Long id) {
        return service.changerEtat(id, true);
    }
}
