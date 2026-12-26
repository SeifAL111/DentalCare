package tn.esprit.dentalcare.coordination.dto;

import jakarta.validation.constraints.NotBlank;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;

import java.time.LocalDateTime;
import java.util.List;

public final class CoordinationDtos {

    private CoordinationDtos() {
    }

    public record PropositionRequest(
            @NotBlank String patientId,
            @NotBlank String serviceCible,
            @NotBlank String titre,
            @NotBlank String description
    ) {
    }

    public record PropositionResponse(
            Long id,
            String patientId,
            String serviceCible,
            String titre,
            String description,
            StatutProposition statut,
            LocalDateTime creeLe,
            LocalDateTime decideLe,
            String decidePar,
            TypeProposition type,
            String resultat
    ) {
    }

    public record ConversationRequest(
            @NotBlank String patientId,
            @NotBlank String sujet,
            @NotBlank String message
    ) {
    }

    public record MessageRequest(
            @NotBlank String auteur,
            @NotBlank String contenu
    ) {
    }

    public record MessageResponse(
            Long id,
            String auteur,
            String contenu,
            LocalDateTime envoyeLe
    ) {
    }

    public record ConversationResponse(
            Long id,
            String patientId,
            String sujet,
            LocalDateTime creeLe,
            List<MessageResponse> messages
    ) {
    }

    public record AuditResponse(
            Long id,
            LocalDateTime horodatage,
            String action,
            String acteur,
            Long propositionId,
            Long conversationId,
            String detail
    ) {
    }
}
