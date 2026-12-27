package tn.esprit.dentalcare.coordination.web;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.service.PropositionService;

import java.util.List;

@RestController
@RequestMapping("/api/propositions")
@RequiredArgsConstructor
public class PropositionController {

    private final PropositionService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Proposition créée, en attente")
    @ApiResponse(responseCode = "400", description = "Champ manquant ou vide")
    public PropositionResponse creer(@Valid @RequestBody PropositionRequest request) {
        return service.creer(request);
    }

    @GetMapping
    @ApiResponse(responseCode = "200", description = "Liste, de la plus récente à la plus ancienne")
    @ApiResponse(responseCode = "400", description = "Statut inconnu")
    public List<PropositionResponse> lister(@RequestParam(required = false) StatutProposition statut) {
        return service.lister(statut);
    }

    @GetMapping("/{id}")
    @ApiResponse(responseCode = "200", description = "Proposition trouvée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Proposition introuvable")
    public PropositionResponse trouver(@PathVariable Long id) {
        return service.trouver(id);
    }

    @PatchMapping("/{id}/approuver")
    @ApiResponse(responseCode = "200", description = "Proposition approuvée, et action exécutée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Proposition introuvable")
    @ApiResponse(responseCode = "409", description = "Déjà décidée, ou déplacement refusé par l'agenda")
    @ApiResponse(responseCode = "503", description = "Agenda indisponible : la proposition reste en attente")
    public PropositionResponse approuver(@PathVariable Long id,
                                         @RequestParam(defaultValue = "praticien-moreau") String decidePar) {
        return service.decider(id, StatutProposition.APPROUVEE, decidePar);
    }

    @PatchMapping("/{id}/rejeter")
    @ApiResponse(responseCode = "200", description = "Proposition rejetée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Proposition introuvable")
    @ApiResponse(responseCode = "409", description = "Déjà décidée")
    public PropositionResponse rejeter(@PathVariable Long id,
                                       @RequestParam(defaultValue = "praticien-moreau") String decidePar) {
        return service.decider(id, StatutProposition.REJETEE, decidePar);
    }
}
