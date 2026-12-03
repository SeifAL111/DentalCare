package tn.esprit.dentalcare.coordination.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.coordination.domain.EntreeAudit;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.AuditResponse;
import tn.esprit.dentalcare.coordination.repository.EntreeAuditRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final EntreeAuditRepository repository;

    @Transactional
    public void enregistrer(String action, String acteur, Long propositionId, Long conversationId, String detail) {
        repository.save(EntreeAudit.builder()
                .horodatage(LocalDateTime.now())
                .action(action)
                .acteur(acteur)
                .propositionId(propositionId)
                .conversationId(conversationId)
                .detail(detail)
                .build());
    }

    @Transactional(readOnly = true)
    public List<AuditResponse> lister() {
        return repository.findAllByOrderByHorodatageDesc().stream()
                .map(e -> new AuditResponse(
                        e.getId(),
                        e.getHorodatage(),
                        e.getAction(),
                        e.getActeur(),
                        e.getPropositionId(),
                        e.getConversationId(),
                        e.getDetail()))
                .toList();
    }
}
