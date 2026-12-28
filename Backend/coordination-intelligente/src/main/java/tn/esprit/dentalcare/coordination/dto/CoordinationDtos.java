package tn.esprit.dentalcare.coordination.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.domain.StatutNotification;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;

import java.time.LocalDateTime;
import java.util.List;

public final class CoordinationDtos {

    private CoordinationDtos() {
    }

    public record PropositionRequest(
            @Schema(example = "patient-ahmed") @NotBlank String patientId,
            @Schema(example = "AGENDA") @NotBlank String serviceCible,
            @Schema(example = "Avancer le contrôle") @NotBlank String titre,
            @Schema(example = "Proposer un rendez-vous de contrôle plus tôt.") @NotBlank String description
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
            String resultat,
            OrigineProposition origine,
            String raison,
            String messagePatient
    ) {
    }

    public record NotificationResponse(
            Long id,
            String patientId,
            String sujet,
            String contenu,
            StatutNotification statut,
            LocalDateTime creeLe
    ) {
    }

    public record ConversationRequest(
            @NotBlank String patientId,
            @Schema(example = "Couronne dent 36") @NotBlank String sujet,
            @Schema(example = "La prothèse est-elle prête ?") @NotBlank String message
    ) {
    }

    public record MessagePatientRequest(
            @Schema(example = "patient-ahmed") @NotBlank String patientId,
            @Schema(example = "Je ne suis pas libre ce jour-là, plutôt un matin ?") @NotBlank @Size(max = 500) String contenu
    ) {
    }

    public record NoteRequest(
            @Schema(example = "patient-ahmed") @NotBlank String patientId,
            @Schema(example = "Détartrage, puis dévitalisation, empreinte et couronne sur la 46.") @NotBlank @Size(max = 500) String note
    ) {
    }

    public record MessageRequest(
            @Schema(example = "praticien-moreau") @NotBlank String auteur,
            @Schema(example = "Le laboratoire confirme pour demain.") @NotBlank String contenu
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
