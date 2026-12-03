package tn.esprit.dentalcare.coordination.web;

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
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.MessageRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.MessageResponse;
import tn.esprit.dentalcare.coordination.service.AssistantService;

import java.util.List;

@RestController
@RequestMapping("/api/assistant/conversations")
@RequiredArgsConstructor
public class AssistantController {

    private final AssistantService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse ouvrir(@Valid @RequestBody ConversationRequest request) {
        return service.ouvrir(request);
    }

    @GetMapping
    public List<ConversationResponse> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    public ConversationResponse detail(@PathVariable Long id) {
        return service.detail(id);
    }

    @PostMapping("/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse ajouter(@PathVariable Long id, @Valid @RequestBody MessageRequest request) {
        return service.ajouter(id, request);
    }
}
