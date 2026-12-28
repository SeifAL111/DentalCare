package tn.esprit.dentalcare.agendaclinique.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.agendaclinique.domain.StatutOffre;
import tn.esprit.dentalcare.agendaclinique.dto.ListeAttenteDtos.OffreResponse;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.RendezVousResponse;
import tn.esprit.dentalcare.agendaclinique.service.ListeAttenteService;

@RestController
@RequestMapping("/api/offres")
@Tag(name = "Offres de créneau", description = "Créneau libéré offert 15 minutes au patient en attente")
public class OffreController {

    private final ListeAttenteService service;

    public OffreController(ListeAttenteService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les offres",
            description = "Filtres facultatifs : patientId, statut.")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucune offre")
    @ApiResponse(responseCode = "400", description = "Statut inconnu")
    public List<OffreResponse> lister(
            @RequestParam(name = "patientId", required = false) String patientId,
            @RequestParam(name = "statut", required = false) StatutOffre statut) {
        return service.listerOffres(patientId, statut);
    }

    @PostMapping("/{id}/accepter")
    @Operation(summary = "Accepter l'offre : le rendez-vous est créé")
    @ApiResponse(responseCode = "200", description = "Rendez-vous créé")
    @ApiResponse(responseCode = "400", description = "Identifiant invalide, ou créneau déjà passé")
    @ApiResponse(responseCode = "404", description = "Offre introuvable")
    @ApiResponse(responseCode = "409", description = "Offre déjà traitée, ou créneau repris par quelqu'un d'autre")
    @ApiResponse(responseCode = "410", description = "Offre expirée : le créneau est proposé au patient suivant")
    public RendezVousResponse accepter(@PathVariable Long id) {
        return service.accepter(id);
    }

    @PostMapping("/{id}/refuser")
    @Operation(summary = "Refuser l'offre : le créneau passe au patient suivant")
    @ApiResponse(responseCode = "200", description = "Offre refusée")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Offre introuvable")
    @ApiResponse(responseCode = "409", description = "Offre déjà traitée")
    public OffreResponse refuser(@PathVariable Long id) {
        return service.refuser(id);
    }

    @PostMapping("/verifier-expirations")
    @Operation(summary = "Vérifier tout de suite les offres expirées",
            description = "Sinon la vérification est automatique, chaque minute.")
    @ApiResponse(responseCode = "200", description = "Nombre d'offres expirées")
    public Map<String, Integer> verifierExpirations() {
        return Map.of("offresExpirees", service.expirerOffresEchues());
    }
}
