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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.agendaclinique.dto.DisponibiliteDtos.DisponibiliteRequest;
import tn.esprit.dentalcare.agendaclinique.dto.DisponibiliteDtos.DisponibiliteResponse;
import tn.esprit.dentalcare.agendaclinique.service.DisponibiliteService;

@RestController
@RequestMapping("/api/disponibilites")
@Tag(name = "Disponibilités", description = "Horaires hebdomadaires des praticiens")
public class DisponibiliteController {

    private final DisponibiliteService service;

    public DisponibiliteController(DisponibiliteService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les plages horaires",
            description = "Filtre facultatif : praticien.")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucune plage")
    public List<DisponibiliteResponse> lister(@RequestParam(name = "praticien", required = false) String praticienId) {
        return service.lister(praticienId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une plage horaire")
    @ApiResponse(responseCode = "200", description = "Plage trouvée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Disponibilité introuvable")
    public DisponibiliteResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter une plage horaire")
    @ApiResponse(responseCode = "201", description = "Plage ajoutée")
    @ApiResponse(responseCode = "400", description = "Champ manquant, ou début après la fin")
    @ApiResponse(responseCode = "409", description = "La plage chevauche une autre plage du praticien")
    public DisponibiliteResponse creer(@Valid @RequestBody DisponibiliteRequest request) {
        return service.creer(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une plage horaire",
            description = "Les rendez-vous déjà confirmés sont gardés : la nouvelle plage sert aux prochaines réservations.")
    @ApiResponse(responseCode = "200", description = "Plage modifiée")
    @ApiResponse(responseCode = "400", description = "Champ manquant, ou début après la fin")
    @ApiResponse(responseCode = "404", description = "Disponibilité introuvable")
    @ApiResponse(responseCode = "409", description = "La plage chevauche une autre plage du praticien")
    public DisponibiliteResponse modifier(@PathVariable Long id, @Valid @RequestBody DisponibiliteRequest request) {
        return service.modifier(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une plage horaire (admin)")
    @ApiResponse(responseCode = "204", description = "Plage supprimée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "403", description = "Réservé au rôle admin")
    @ApiResponse(responseCode = "404", description = "Disponibilité introuvable")
    public void supprimer(@PathVariable Long id) {
        service.supprimer(id);
    }
}
