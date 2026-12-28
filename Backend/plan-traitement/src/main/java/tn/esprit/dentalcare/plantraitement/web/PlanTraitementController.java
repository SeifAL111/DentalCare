package tn.esprit.dentalcare.plantraitement.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.plantraitement.dto.CreatePlanRequest;
import tn.esprit.dentalcare.plantraitement.dto.DevisResponse;
import tn.esprit.dentalcare.plantraitement.dto.EcheanceResponse;
import tn.esprit.dentalcare.plantraitement.dto.EtapeRequest;
import tn.esprit.dentalcare.plantraitement.dto.EtapeResponse;
import tn.esprit.dentalcare.plantraitement.dto.FactureResponse;
import tn.esprit.dentalcare.plantraitement.dto.PlanResponse;
import tn.esprit.dentalcare.plantraitement.dto.UpdatePlanRequest;
import tn.esprit.dentalcare.plantraitement.service.PlanTraitementService;

@RestController
@RequestMapping("/api/plans")
@Tag(name = "Plans de traitement")
public class PlanTraitementController {

    private final PlanTraitementService service;

    public PlanTraitementController(PlanTraitementService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a draft treatment plan")
    @ApiResponse(responseCode = "201", description = "Plan créé")
    @ApiResponse(responseCode = "400", description = "Champ invalide, ordre en double ou dent hors de 11 à 48")
    @ApiResponse(responseCode = "404", description = "Acte absent du catalogue")
    @ApiResponse(responseCode = "409", description = "Acte impossible : la dent est absente dans l'odontogramme")
    public PlanResponse create(@Valid @RequestBody CreatePlanRequest request) {
        return service.create(request);
    }

    @GetMapping
    @Operation(summary = "List plans (optionally filter by patientId)")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucun plan")
    public List<PlanResponse> findAll(@RequestParam(required = false) String patientId) {
        if (patientId != null && !patientId.isBlank()) {
            return service.findByPatient(patientId);
        }
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get plan by id")
    @ApiResponse(responseCode = "200", description = "Plan trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    public PlanResponse get(@PathVariable Long id) {
        return service.getById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update draft plan (patientId only)")
    @ApiResponse(responseCode = "200", description = "Plan modifié")
    @ApiResponse(responseCode = "400", description = "patientId vide, ou identifiant invalide")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    @ApiResponse(responseCode = "409", description = "Seul un plan BROUILLON peut être modifié")
    public PlanResponse update(@PathVariable Long id, @Valid @RequestBody UpdatePlanRequest request) {
        return service.update(id, request);
    }

    @GetMapping("/{id}/etapes")
    @Operation(summary = "List steps of a plan")
    @ApiResponse(responseCode = "200", description = "Étapes dans l'ordre")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    public List<EtapeResponse> listEtapes(@PathVariable Long id) {
        return service.listEtapes(id);
    }

    @GetMapping("/{id}/etapes/{etapeId}")
    @Operation(summary = "Get one step")
    @ApiResponse(responseCode = "200", description = "Étape trouvée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan ou étape introuvable")
    public EtapeResponse getEtape(@PathVariable Long id, @PathVariable Long etapeId) {
        return service.getEtape(id, etapeId);
    }

    @PostMapping("/{id}/etapes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a step to a draft plan")
    @ApiResponse(responseCode = "201", description = "Étape ajoutée, devis recalculé")
    @ApiResponse(responseCode = "400", description = "Champ invalide, ordre en double ou dent hors de 11 à 48")
    @ApiResponse(responseCode = "404", description = "Plan introuvable, ou acte absent du catalogue")
    @ApiResponse(responseCode = "409", description = "Plan qui n'est pas BROUILLON, ou dent absente dans l'odontogramme")
    public EtapeResponse addEtape(@PathVariable Long id, @Valid @RequestBody EtapeRequest request) {
        return service.addEtape(id, request);
    }

    @PutMapping("/{id}/etapes/{etapeId}")
    @Operation(summary = "Update a step on a draft plan")
    @ApiResponse(responseCode = "200", description = "Étape modifiée, devis recalculé")
    @ApiResponse(responseCode = "400", description = "Champ invalide, ordre en double ou dent hors de 11 à 48")
    @ApiResponse(responseCode = "404", description = "Plan ou étape introuvable, ou acte absent du catalogue")
    @ApiResponse(responseCode = "409", description = "Plan qui n'est pas BROUILLON, ou dent absente dans l'odontogramme")
    public EtapeResponse updateEtape(
            @PathVariable Long id,
            @PathVariable Long etapeId,
            @Valid @RequestBody EtapeRequest request) {
        return service.updateEtape(id, etapeId, request);
    }

    @DeleteMapping("/{id}/etapes/{etapeId}")
    @PreAuthorize("hasRole('admin')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a step from a draft plan")
    @ApiResponse(responseCode = "204", description = "Étape supprimée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "403", description = "Réservé au rôle admin")
    @ApiResponse(responseCode = "404", description = "Plan ou étape introuvable")
    @ApiResponse(responseCode = "409", description = "Seul un plan BROUILLON peut être modifié")
    public void deleteEtape(@PathVariable Long id, @PathVariable Long etapeId) {
        service.deleteEtape(id, etapeId);
    }

    @PatchMapping("/{id}/proposer")
    @Operation(summary = "Move plan BROUILLON → PROPOSE")
    @ApiResponse(responseCode = "200", description = "Plan proposé")
    @ApiResponse(responseCode = "400", description = "Plan sans étape, ou identifiant invalide")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    @ApiResponse(responseCode = "409", description = "Le plan n'est pas BROUILLON, ou une dent est absente dans l'odontogramme")
    public PlanResponse proposer(@PathVariable Long id) {
        return service.proposer(id);
    }

    @PatchMapping("/{id}/accepter")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Accept quotation (PROPOSE → ACCEPTE). Starts the Saga with Agenda and Laboratoire (RabbitMQ).",
            description = "Un patient accepte seulement son plan. L'équipe enregistre un accord donné à la clinique. "
                    + "Le nom gardé avec le devis vient du token.")
    @ApiResponse(responseCode = "202", description = "Plan accepté, agenda et laboratoire prévenus par RabbitMQ")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "403", description = "Un patient, pour le plan d'un autre ou pour réserver les séances")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    @ApiResponse(responseCode = "409", description = "Le plan n'est pas PROPOSE")
    public PlanResponse accepter(
            @PathVariable Long id,
            @Parameter(description = "true : l'agenda réserve toutes les séances. Sinon une personne les réserve.")
            @RequestParam(defaultValue = "false") boolean reserver,
            @Parameter(hidden = true) Authentication connecte) {
        String compte = compte(connecte);
        if (!estPatient(connecte)) {
            return service.accepter(id, reserver, compte);
        }
        if (reserver) {
            throw new ApiException(HttpStatus.FORBIDDEN, "La clinique réserve les séances après l'accord du patient");
        }
        return service.accepterParLePatient(id, compte);
    }

    @PatchMapping("/{id}/reserver-seances")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Ask Agenda to book every session of an ACCEPTE plan (RabbitMQ)",
            description = "Réservé à l'équipe. Si l'agenda refuse, le plan reste accepté et garde le motif.")
    @ApiResponse(responseCode = "202", description = "Agenda prévenu par RabbitMQ")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    @ApiResponse(responseCode = "409", description = "Le plan n'est pas ACCEPTE")
    public PlanResponse reserverSeances(@PathVariable Long id) {
        return service.reserverSeances(id);
    }

    @PatchMapping("/{id}/demarrer")
    @Operation(summary = "Start plan (ACCEPTE → EN_COURS)")
    @ApiResponse(responseCode = "200", description = "Soins démarrés")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    @ApiResponse(responseCode = "409", description = "Le plan n'est pas ACCEPTE")
    public PlanResponse demarrer(@PathVariable Long id) {
        return service.demarrer(id);
    }

    @PatchMapping("/{id}/abandonner")
    @Operation(summary = "Abandon plan")
    @ApiResponse(responseCode = "200", description = "Plan abandonné")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    @ApiResponse(responseCode = "409", description = "Le plan est déjà TERMINE")
    public PlanResponse abandonner(@PathVariable Long id) {
        return service.abandonner(id);
    }

    @PostMapping("/{id}/etapes/{etapeId}/realiser")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Mark step as done and issue invoice")
    @ApiResponse(responseCode = "201", description = "Étape réalisée, facture émise")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan ou étape introuvable")
    @ApiResponse(responseCode = "409", description = "Plan non accepté, étape déjà faite, étape précédente non faite ou cicatrisation en cours")
    public FactureResponse realiserEtape(@PathVariable Long id, @PathVariable Long etapeId) {
        return service.realiserEtape(id, etapeId);
    }

    @PatchMapping("/{id}/etapes/{etapeId}/debloquer")
    @Operation(summary = "Unlock a step that waits for healing (409 if it does not wait)")
    @ApiResponse(responseCode = "200", description = "Étape débloquée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan ou étape introuvable")
    @ApiResponse(responseCode = "409", description = "L'étape n'attend pas de cicatrisation")
    public EtapeResponse debloquer(@PathVariable Long id, @PathVariable Long etapeId) {
        return service.debloquer(id, etapeId);
    }

    @GetMapping("/{id}/devis")
    @Operation(summary = "Get quotation for plan")
    @ApiResponse(responseCode = "200", description = "Devis du plan")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan ou devis introuvable")
    public DevisResponse devis(@PathVariable Long id) {
        return service.getDevis(id);
    }

    @GetMapping("/{id}/echeancier")
    @Operation(summary = "Get payment schedule for plan")
    @ApiResponse(responseCode = "200", description = "Échéances du plan")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    public List<EcheanceResponse> echeancier(@PathVariable Long id) {
        return service.getEcheancier(id);
    }

    @GetMapping("/{id}/factures")
    @Operation(summary = "List invoices issued for plan")
    @ApiResponse(responseCode = "200", description = "Factures du plan")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    public List<FactureResponse> factures(@PathVariable Long id) {
        return service.getFactures(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete draft plan only")
    @ApiResponse(responseCode = "204", description = "Plan supprimé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "403", description = "Réservé au rôle admin")
    @ApiResponse(responseCode = "404", description = "Plan introuvable")
    @ApiResponse(responseCode = "409", description = "Seul un plan BROUILLON peut être supprimé")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    private static boolean estPatient(Authentication connecte) {
        return connecte != null && connecte.getAuthorities().stream().anyMatch(r -> "ROLE_patient".equals(r.getAuthority()));
    }

    /** Nom du compte Keycloak, ou null quand la sécurité est coupée. */
    private static String compte(Authentication connecte) {
        return connecte != null && connecte.getPrincipal() instanceof Jwt jwt ? jwt.getClaimAsString("preferred_username") : null;
    }
}
