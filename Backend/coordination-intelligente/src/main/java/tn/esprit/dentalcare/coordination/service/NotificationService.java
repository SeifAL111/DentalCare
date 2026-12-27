package tn.esprit.dentalcare.coordination.service;

import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.coordination.domain.Notification;
import tn.esprit.dentalcare.coordination.domain.StatutNotification;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.NotificationResponse;
import tn.esprit.dentalcare.coordination.notification.NotificationPort;
import tn.esprit.dentalcare.coordination.repository.NotificationRepository;

/** Écrit au patient, garde une copie du message et une trace dans le journal d'audit. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final NotificationPort port;
    private final AuditService audit;

    @Transactional
    public StatutNotification prevenir(String patientId, String sujet, String contenu) {
        StatutNotification statut = port.envoyer(patientId, sujet, contenu);
        notifications.save(Notification.builder().patientId(patientId).sujet(sujet).contenu(contenu)
                .statut(statut).creeLe(LocalDateTime.now()).build());
        audit.enregistrer("MESSAGE_AU_PATIENT", "systeme", null, null, patientId + " (" + statut + ") : " + contenu);
        return statut;
    }

    /** patientId null = tous les patients. */
    @Transactional(readOnly = true)
    public List<NotificationResponse> lister(String patientId) {
        List<Notification> liste = patientId == null
                ? notifications.findAllByOrderByCreeLeDesc()
                : notifications.findByPatientIdOrderByCreeLeDesc(patientId);
        return liste.stream()
                .map(n -> new NotificationResponse(n.getId(), n.getPatientId(), n.getSujet(), n.getContenu(), n.getStatut(), n.getCreeLe()))
                .toList();
    }
}
