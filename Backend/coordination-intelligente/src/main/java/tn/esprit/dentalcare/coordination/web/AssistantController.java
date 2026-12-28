package tn.esprit.dentalcare.coordination.web;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.ConversationRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.ConversationResponse;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.MessagePatientRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.MessageRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.NoteRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.MessageResponse;
import tn.esprit.dentalcare.coordination.service.AssistantService;
import tn.esprit.dentalcare.coordination.service.NoteCliniqueService;

import java.util.List;

@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {

    private final AssistantService service;
    private final NoteCliniqueService notes;

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @ApiResponse(responseCode = "202", description = "Message du patient reçu ; une proposition arrive ensuite")
    @ApiResponse(responseCode = "400", description = "Champ manquant ou vide, ou message de plus de 500 caractères")
    public void recevoir(@Valid @RequestBody MessagePatientRequest request) {
        service.recevoir(request.patientId().trim(), request.contenu().trim());
    }

    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Proposition de plan, à approuver par un dentiste")
    @ApiResponse(responseCode = "400", description = "Champ manquant ou vide, ou note de plus de 500 caractères")
    @ApiResponse(responseCode = "422", description = "Note non comprise : le plan s'écrit à la main")
    @ApiResponse(responseCode = "503", description = "plan-traitement indisponible : le catalogue ne peut pas être lu")
    public PropositionResponse proposerUnPlan(@Valid @RequestBody NoteRequest request) {
        return notes.proposerUnPlan(request.patientId().trim(), request.note().trim());
    }

    @PostMapping("/conversations")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Conversation ouverte")
    @ApiResponse(responseCode = "400", description = "Champ manquant ou vide")
    public ConversationResponse ouvrir(@Valid @RequestBody ConversationRequest request) {
        return service.ouvrir(request);
    }

    @GetMapping("/conversations")
    @ApiResponse(responseCode = "200", description = "Conversations, sans leurs messages")
    public List<ConversationResponse> lister() {
        return service.lister();
    }

    @GetMapping("/conversations/{id}")
    @ApiResponse(responseCode = "200", description = "Conversation avec ses messages")
    @ApiResponse(responseCode = "400", description = "Identifiant qui n'est pas un nombre")
    @ApiResponse(responseCode = "404", description = "Conversation introuvable")
    public ConversationResponse detail(@PathVariable Long id) {
        return service.detail(id);
    }

    @PostMapping("/conversations/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Message ajouté")
    @ApiResponse(responseCode = "400", description = "Champ manquant ou vide, ou identifiant invalide")
    @ApiResponse(responseCode = "404", description = "Conversation introuvable")
    public MessageResponse ajouter(@PathVariable Long id, @Valid @RequestBody MessageRequest request) {
        return service.ajouter(id, request);
    }
}
