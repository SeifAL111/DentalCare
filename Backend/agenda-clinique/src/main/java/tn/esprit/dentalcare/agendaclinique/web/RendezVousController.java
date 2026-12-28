package tn.esprit.dentalcare.agendaclinique.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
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
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ActeAPlanifierResponse;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.DeplacementRequest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.RendezVousResponse;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ReservationRequest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.UrgenceRequest;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;
import tn.esprit.dentalcare.agendaclinique.service.RendezVousService;

@RestController
@RequestMapping("/api/rdv")
@Tag(name = "Rendez-vous", description = "Réservation sans double réservation, annulation, déplacement, urgence")
public class RendezVousController {

    private final RendezVousService service;
    private final ActeAPlanifierService actesAPlanifier;

    public RendezVousController(RendezVousService service, ActeAPlanifierService actesAPlanifier) {
        this.service = service;
        this.actesAPlanifier = actesAPlanifier;
    }

    @GetMapping
    @Operation(summary = "Lister les rendez-vous",
            description = "Filtres facultatifs : patientId, praticien, date. Un patient doit demander les siens (?patientId=).")
    @ApiResponse(responseCode = "200", description = "Liste, vide si aucun rendez-vous")
    @ApiResponse(responseCode = "400", description = "Date invalide")
    public List<RendezVousResponse> lister(
            @RequestParam(name = "patientId", required = false) String patientId,
            @RequestParam(name = "praticien", required = false) String praticienId,
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.lister(patientId, praticienId, date);
    }

    @GetMapping("/a-planifier")
    @Operation(summary = "Actes des plans acceptés qui attendent un rendez-vous",
            description = "Reçus par RabbitMQ (plan.accepte).")
    @ApiResponse(responseCode = "200", description = "Liste, vide si rien à planifier")
    public List<ActeAPlanifierResponse> aPlanifier() {
        return actesAPlanifier.lister();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un rendez-vous")
    @ApiResponse(responseCode = "200", description = "Rendez-vous trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    public RendezVousResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Réserver un créneau")
    @ApiResponse(responseCode = "201", description = "Rendez-vous confirmé")
    @ApiResponse(responseCode = "400", description = "Champ manquant, acte inconnu, date passée ou praticien non disponible")
    @ApiResponse(responseCode = "404", description = "Fauteuil introuvable")
    @ApiResponse(responseCode = "409", description = "Fauteuil hors service, ou fauteuil, praticien ou patient déjà pris")
    public RendezVousResponse reserver(@Valid @RequestBody ReservationRequest request) {
        return service.reserver(request);
    }

    @PatchMapping("/{id}/annuler")
    @Operation(summary = "Annuler et libérer le créneau",
            description = "Le créneau est offert 15 minutes au premier patient de la liste d'attente.")
    @ApiResponse(responseCode = "200", description = "Rendez-vous annulé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Rendez-vous déjà annulé, déplacé ou terminé")
    public RendezVousResponse annuler(@PathVariable Long id) {
        return service.annuler(id);
    }

    @PatchMapping("/{id}/deplacer")
    @Operation(summary = "Déplacer un rendez-vous",
            description = "L'ancien passe à DEPLACE, la réponse est le nouveau rendez-vous.")
    @ApiResponse(responseCode = "200", description = "Nouveau rendez-vous")
    @ApiResponse(responseCode = "400", description = "Date absente ou passée, ou praticien non disponible")
    @ApiResponse(responseCode = "404", description = "Rendez-vous ou fauteuil introuvable")
    @ApiResponse(responseCode = "409", description = "Rendez-vous déjà clos, ou nouveau créneau déjà pris")
    public RendezVousResponse deplacer(@PathVariable Long id, @Valid @RequestBody DeplacementRequest request) {
        return service.deplacer(id, request);
    }

    @PatchMapping("/{id}/terminer")
    @Operation(summary = "Marquer le rendez-vous TERMINE")
    @ApiResponse(responseCode = "200", description = "Rendez-vous terminé")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Rendez-vous déjà annulé, déplacé ou terminé")
    public RendezVousResponse terminer(@PathVariable Long id) {
        return service.terminer(id);
    }

    @PatchMapping("/{id}/absent")
    @Operation(summary = "Marquer le patient ABSENT")
    @ApiResponse(responseCode = "200", description = "Patient absent")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @ApiResponse(responseCode = "409", description = "Rendez-vous déjà annulé, déplacé ou terminé")
    public RendezVousResponse absent(@PathVariable Long id) {
        return service.marquerAbsent(id);
    }

    @PostMapping("/urgence")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Réserver le premier créneau d'urgence libre",
            description = "Dans les 3 prochains jours, par exemple après une complication signalée.")
    @ApiResponse(responseCode = "201", description = "Rendez-vous d'urgence confirmé")
    @ApiResponse(responseCode = "400", description = "Patient absent ou acte inconnu")
    @ApiResponse(responseCode = "409", description = "Aucun créneau d'urgence libre")
    public RendezVousResponse urgence(@Valid @RequestBody UrgenceRequest request) {
        return service.reserverUrgence(request);
    }
}
