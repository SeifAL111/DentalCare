package tn.esprit.dentalcare.laboratoire.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.laboratoire.domain.StatutProthese;
import tn.esprit.dentalcare.laboratoire.dto.CommandeRequest;
import tn.esprit.dentalcare.laboratoire.dto.CommandeResponse;
import tn.esprit.dentalcare.laboratoire.dto.LaboratoireRequest;
import tn.esprit.dentalcare.laboratoire.dto.LaboratoireResponse;
import tn.esprit.dentalcare.laboratoire.dto.RetoucheResponse;
import tn.esprit.dentalcare.laboratoire.service.CommandeProtheseService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LaboratoireController {

    private static final String LABORATOIRES = "Laboratoires";
    private static final String PROTHESES = "Commandes de prothèses";

    private final CommandeProtheseService service;

    // --- Endpoints Laboratoires ---

    @PostMapping("/laboratoires")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Ajouter un laboratoire partenaire")
    @ApiResponse(responseCode = "201", description = "Laboratoire créé, en service")
    @ApiResponse(responseCode = "400", description = "Nom absent, téléphone ou e-mail invalide")
    public ResponseEntity<LaboratoireResponse> creerLaboratoire(@Valid @RequestBody LaboratoireRequest request) {
        return new ResponseEntity<>(LaboratoireResponse.from(service.creerLaboratoire(request)), HttpStatus.CREATED);
    }

    @GetMapping("/laboratoires")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Lister les laboratoires")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucun laboratoire")
    public ResponseEntity<List<LaboratoireResponse>> listerLaboratoires() {
        return ResponseEntity.ok(service.listerLaboratoires().stream().map(LaboratoireResponse::from).toList());
    }

    @GetMapping("/laboratoires/{id}")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Détail d'un laboratoire")
    @ApiResponse(responseCode = "200", description = "Laboratoire trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Laboratoire introuvable")
    public ResponseEntity<LaboratoireResponse> getLaboratoire(@PathVariable Long id) {
        return ResponseEntity.ok(LaboratoireResponse.from(service.trouverLaboratoire(id)));
    }

    @PutMapping("/laboratoires/{id}")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Modifier les coordonnées d'un laboratoire", description = "L'état « suspendu » ne change pas.")
    @ApiResponse(responseCode = "200", description = "Laboratoire modifié")
    @ApiResponse(responseCode = "400", description = "Nom absent, téléphone ou e-mail invalide")
    @ApiResponse(responseCode = "404", description = "Laboratoire introuvable")
    public ResponseEntity<LaboratoireResponse> modifierLaboratoire(@PathVariable Long id,
            @Valid @RequestBody LaboratoireRequest request) {
        return ResponseEntity.ok(LaboratoireResponse.from(service.modifierLaboratoire(id, request)));
    }

    @DeleteMapping("/laboratoires/{id}")
    @PreAuthorize("hasRole('admin')")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Supprimer un laboratoire sans commande (admin)",
            description = "Un laboratoire qui a déjà reçu une commande garde son historique : il se suspend, il ne se supprime pas.")
    @ApiResponse(responseCode = "204", description = "Laboratoire supprimé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "403", description = "Réservé au rôle admin")
    @ApiResponse(responseCode = "404", description = "Laboratoire introuvable")
    @ApiResponse(responseCode = "409", description = "Le laboratoire a des commandes")
    public ResponseEntity<Void> supprimerLaboratoire(@PathVariable Long id) {
        service.supprimerLaboratoire(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/laboratoires/{id}/commandes")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Commandes d'un laboratoire")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucune commande")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Laboratoire introuvable")
    public ResponseEntity<List<CommandeResponse>> listerCommandesParLaboratoire(@PathVariable Long id) {
        return ResponseEntity.ok(service.listerParLaboratoire(id).stream().map(CommandeResponse::from).toList());
    }

    @PatchMapping("/laboratoires/{id}/suspendre")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Suspendre : plus de nouvelle commande", description = "Les commandes en cours continuent. "
            + "Si tous les laboratoires sont suspendus, un plan accepté avec une couronne est annulé (Saga).")
    @ApiResponse(responseCode = "200", description = "Laboratoire suspendu")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Laboratoire introuvable")
    public ResponseEntity<LaboratoireResponse> suspendre(@PathVariable Long id) {
        return ResponseEntity.ok(LaboratoireResponse.from(service.suspendre(id)));
    }

    @PatchMapping("/laboratoires/{id}/reprendre")
    @Tag(name = LABORATOIRES)
    @Operation(summary = "Remettre un laboratoire en service")
    @ApiResponse(responseCode = "200", description = "Laboratoire en service")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Laboratoire introuvable")
    public ResponseEntity<LaboratoireResponse> reprendre(@PathVariable Long id) {
        return ResponseEntity.ok(LaboratoireResponse.from(service.reprendre(id)));
    }

    // --- Endpoints Prothèses ---

    @GetMapping("/protheses")
    @Tag(name = PROTHESES)
    @Operation(summary = "Lister les commandes, la plus récente en premier")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucune commande")
    public ResponseEntity<List<CommandeResponse>> listerCommandes() {
        return ResponseEntity.ok(service.listerCommandes().stream().map(CommandeResponse::from).toList());
    }

    @PostMapping("/protheses")
    @Tag(name = PROTHESES)
    @Operation(summary = "Commander une prothèse", description = "Un plan accepté crée aussi ses commandes tout seul (plan.accepte).")
    @ApiResponse(responseCode = "201", description = "Commande créée, EN_ATTENTE")
    @ApiResponse(responseCode = "400", description = "Champ manquant ou invalide, laboratoireId absent")
    @ApiResponse(responseCode = "404", description = "Laboratoire introuvable")
    @ApiResponse(responseCode = "409", description = "Laboratoire suspendu")
    public ResponseEntity<CommandeResponse> creerCommande(
            @Valid @RequestBody CommandeRequest commande,
            @Parameter(example = "1") @RequestParam Long laboratoireId) {
        return new ResponseEntity<>(
                CommandeResponse.from(service.creerCommande(commande.versCommande(), laboratoireId)), HttpStatus.CREATED);
    }

    @GetMapping("/protheses/{id}")
    @Tag(name = PROTHESES)
    @Operation(summary = "Détail d'une commande")
    @ApiResponse(responseCode = "200", description = "Commande trouvée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    public ResponseEntity<CommandeResponse> getCommande(@PathVariable Long id) {
        return ResponseEntity.ok(CommandeResponse.from(service.trouverParId(id)));
    }

    @PatchMapping("/protheses/{id}/statut")
    @Tag(name = PROTHESES)
    @Operation(summary = "Passer à l'étape suivante", description = "EN_ATTENTE → ACCEPTEE → EN_FABRICATION → CONTROLE → "
            + "PRETE → LIVREE → POSEE. ANNULEE est possible avant la fabrication. PRETE publie prothese.prete.")
    @ApiResponse(responseCode = "200", description = "Statut changé")
    @ApiResponse(responseCode = "400", description = "Statut inconnu")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    @ApiResponse(responseCode = "409", description = "Transition interdite")
    public ResponseEntity<CommandeResponse> changerStatut(
            @PathVariable Long id,
            @RequestParam StatutProthese statut) {
        return ResponseEntity.ok(CommandeResponse.from(service.changerStatut(id, statut)));
    }

    @PostMapping("/protheses/{id}/retouches")
    @Tag(name = PROTHESES)
    @Operation(summary = "Demander une retouche", description = "Possible depuis CONTROLE, LIVREE ou POSEE.")
    @ApiResponse(responseCode = "201", description = "Retouche demandée, la commande passe à RETOUCHE")
    @ApiResponse(responseCode = "400", description = "Motif absent ou trop long")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    @ApiResponse(responseCode = "409", description = "La prothèse n'est pas encore fabriquée, ou la commande est annulée")
    public ResponseEntity<RetoucheResponse> ajouterRetouche(
            @PathVariable Long id,
            @Parameter(example = "Occlusion trop haute") @RequestParam
            @NotBlank(message = "motif : obligatoire") @Size(max = 255, message = "motif : 255 caractères au maximum") String motif) {
        return new ResponseEntity<>(RetoucheResponse.from(service.ajouterRetouche(id, motif)), HttpStatus.CREATED);
    }

    @GetMapping("/protheses/{id}/retouches")
    @Tag(name = PROTHESES)
    @Operation(summary = "Retouches demandées sur une commande")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucune retouche")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Commande introuvable")
    public ResponseEntity<List<RetoucheResponse>> listerRetouches(@PathVariable Long id) {
        return ResponseEntity.ok(service.listerRetouches(id).stream().map(RetoucheResponse::from).toList());
    }

    @GetMapping("/protheses/en-retard")
    @Tag(name = PROTHESES)
    @Operation(summary = "Commandes dont la date promise est passée, pas encore livrées")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucun retard")
    public ResponseEntity<List<CommandeResponse>> getCommandesEnRetard() {
        return ResponseEntity.ok(service.listerCommandesEnRetard().stream().map(CommandeResponse::from).toList());
    }
}
