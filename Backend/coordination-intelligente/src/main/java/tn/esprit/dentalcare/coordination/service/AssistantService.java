package tn.esprit.dentalcare.coordination.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.coordination.domain.Conversation;
import tn.esprit.dentalcare.coordination.domain.Message;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.ConversationRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.ConversationResponse;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.MessageRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.MessageResponse;
import tn.esprit.dentalcare.coordination.repository.ConversationRepository;
import tn.esprit.dentalcare.coordination.repository.MessageRepository;
import tn.esprit.dentalcare.coordination.web.ResourceNotFoundException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AssistantService {

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final AuditService auditService;
    private final ApplicationEventPublisher evenements;

    @Transactional
    public ConversationResponse ouvrir(ConversationRequest request) {
        Conversation saved = conversations.save(Conversation.builder()
                .patientId(request.patientId().trim())
                .sujet(request.sujet().trim())
                .creeLe(LocalDateTime.now())
                .build());
        ajouter(saved.getId(), new MessageRequest("praticien-moreau", request.message()));
        return detail(saved.getId());
    }

    /** Message automatique : dans la dernière conversation du patient, ou dans une nouvelle s'il n'en a pas. */
    @Transactional
    public void ecrire(String patientId, String sujet, String contenu) {
        ecrire(patientId, sujet, "systeme", contenu);
    }

    /** Message reçu d'un patient. L'agent Secrétaire le lit après l'enregistrement (voir SecretariatService). */
    @Transactional
    public void recevoir(String patientId, String contenu) {
        ecrire(patientId, "Message du patient", patientId, contenu);
        evenements.publishEvent(new MessagePatientRecu(patientId, contenu));
    }

    private void ecrire(String patientId, String sujet, String auteur, String contenu) {
        Conversation conversation = conversations.findFirstByPatientIdOrderByCreeLeDesc(patientId)
                .orElseGet(() -> conversations.save(Conversation.builder()
                        .patientId(patientId)
                        .sujet(sujet)
                        .creeLe(LocalDateTime.now())
                        .build()));
        ajouter(conversation.getId(), new MessageRequest(auteur, contenu));
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> lister() {
        return conversations.findAllByOrderByCreeLeDesc().stream()
                .map(c -> new ConversationResponse(c.getId(), c.getPatientId(), c.getSujet(), c.getCreeLe(), List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConversationResponse detail(Long id) {
        Conversation conversation = charger(id);
        List<MessageResponse> thread = messages.findByConversationIdOrderByEnvoyeLeAsc(id).stream()
                .map(this::toMessage)
                .toList();
        return new ConversationResponse(
                conversation.getId(),
                conversation.getPatientId(),
                conversation.getSujet(),
                conversation.getCreeLe(),
                thread);
    }

    @Transactional
    public MessageResponse ajouter(Long conversationId, MessageRequest request) {
        charger(conversationId);
        Message saved = messages.save(Message.builder()
                .conversationId(conversationId)
                .auteur(request.auteur().trim())
                .contenu(request.contenu().trim())
                .envoyeLe(LocalDateTime.now())
                .build());
        auditService.enregistrer(
                "MESSAGE_AJOUTE",
                saved.getAuteur(),
                null,
                conversationId,
                saved.getContenu());
        return toMessage(saved);
    }

    private Conversation charger(Long id) {
        return conversations.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation introuvable : " + id));
    }

    private MessageResponse toMessage(Message message) {
        return new MessageResponse(message.getId(), message.getAuteur(), message.getContenu(), message.getEnvoyeLe());
    }
}
