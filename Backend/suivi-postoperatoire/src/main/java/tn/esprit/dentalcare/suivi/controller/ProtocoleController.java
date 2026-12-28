package tn.esprit.dentalcare.suivi.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import tn.esprit.dentalcare.suivi.dto.ProtocoleRequest;
import tn.esprit.dentalcare.suivi.dto.ProtocoleResponse;
import tn.esprit.dentalcare.suivi.service.ProtocoleService;

import java.util.List;

@RestController
@RequestMapping("/api/protocoles")
@Tag(name = "Protocoles", description = "Endpoints de gestion des protocoles de suivi post-opératoire")
public class ProtocoleController {

    private final ProtocoleService protocoleService;

    public ProtocoleController(ProtocoleService protocoleService) {
        this.protocoleService = protocoleService;
    }

    @PostMapping
    @Operation(summary = "Créer un nouveau protocole de suivi avec ses questions",
            description = "Enregistre un protocole rattaché à un code d'acte dentaire unique avec sa liste de jours et ses questions de suivi.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Protocole créé avec succès",
                    content = @Content(schema = @Schema(implementation = ProtocoleResponse.class))),
            @ApiResponse(responseCode = "400", description = "Données invalides dans la requête"),
            @ApiResponse(responseCode = "409", description = "Un protocole existe déjà pour cet acte")
    })
    public ResponseEntity<ProtocoleResponse> createProtocole(@Valid @RequestBody ProtocoleRequest request) {
        ProtocoleResponse response = protocoleService.createProtocole(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    @Operation(summary = "Lister tous les protocoles post-opératoires")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des protocoles récupérée avec succès")
    })
    public ResponseEntity<List<ProtocoleResponse>> getAllProtocoles() {
        return ResponseEntity.ok(protocoleService.getAllProtocoles());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtenir un protocole par son identifiant")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Protocole trouvé"),
            @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre"),
            @ApiResponse(responseCode = "404", description = "Protocole introuvable")
    })
    public ResponseEntity<ProtocoleResponse> getProtocoleById(@PathVariable Long id) {
        return ResponseEntity.ok(protocoleService.getProtocoleById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un protocole et ses questions",
            description = "Une question garde son identifiant si son libellé ne change pas. Les suivis en cours utilisent le protocole modifié.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Protocole modifié",
                    content = @Content(schema = @Schema(implementation = ProtocoleResponse.class))),
            @ApiResponse(responseCode = "400", description = "Données invalides, ou deux questions avec le même libellé"),
            @ApiResponse(responseCode = "404", description = "Protocole introuvable"),
            @ApiResponse(responseCode = "409", description = "Acte déjà pris par un autre protocole, acte changé alors qu'il existe des suivis, ou question retirée alors qu'un patient y a répondu")
    })
    public ResponseEntity<ProtocoleResponse> updateProtocole(@PathVariable Long id,
                                                             @Valid @RequestBody ProtocoleRequest request) {
        return ResponseEntity.ok(protocoleService.updateProtocole(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    @Operation(summary = "Supprimer un protocole post-opératoire",
            description = "Supprime un protocole et ses questions associées (opération CRUD DELETE).")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Protocole supprimé avec succès"),
            @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre"),
            @ApiResponse(responseCode = "403", description = "Réservé au rôle admin"),
            @ApiResponse(responseCode = "404", description = "Protocole introuvable"),
            @ApiResponse(responseCode = "409", description = "Des suivis utilisent ce protocole")
    })
    public ResponseEntity<Void> deleteProtocole(@PathVariable Long id) {
        protocoleService.deleteProtocole(id);
        return ResponseEntity.noContent().build();
    }
}
