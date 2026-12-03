package tn.esprit.dentalcare.coordination.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.repository.PropositionRepository;
import tn.esprit.dentalcare.coordination.web.ResourceNotFoundException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PropositionService {

    private final PropositionRepository repository;
    private final AuditService auditService;

    @Transactional
    public PropositionResponse creer(PropositionRequest request) {
        Proposition saved = repository.save(Proposition.builder()
                .patientId(request.patientId().trim())
                .serviceCible(request.serviceCible().trim())
                .titre(request.titre().trim())
                .description(request.description().trim())
                .statut(StatutProposition.EN_ATTENTE)
                .creeLe(LocalDateTime.now())
                .build());
        auditService.enregistrer(
                "PROPOSITION_CREEE",
                "systeme",
                saved.getId(),
                null,
                saved.getTitre());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PropositionResponse> lister(StatutProposition statut) {
        List<Proposition> rows = statut == null
                ? repository.findAllByOrderByCreeLeDesc()
                : repository.findByStatutOrderByCreeLeDesc(statut);
        return rows.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PropositionResponse trouver(Long id) {
        return toResponse(charger(id));
    }

    @Transactional
    public PropositionResponse decider(Long id, StatutProposition decision, String decidePar) {
        if (decision != StatutProposition.APPROUVEE && decision != StatutProposition.REJETEE) {
            throw new IllegalStateException("Décision attendue : APPROUVEE ou REJETEE");
        }
        Proposition proposition = charger(id);
        if (proposition.getStatut() != StatutProposition.EN_ATTENTE) {
            throw new IllegalStateException(
                    "La proposition " + id + " est déjà " + proposition.getStatut());
        }
        proposition.setStatut(decision);
        proposition.setDecideLe(LocalDateTime.now());
        proposition.setDecidePar(decidePar);
        Proposition saved = repository.save(proposition);
        auditService.enregistrer(
                decision == StatutProposition.APPROUVEE ? "PROPOSITION_APPROUVEE" : "PROPOSITION_REJETEE",
                decidePar,
                saved.getId(),
                null,
                saved.getTitre());
        return toResponse(saved);
    }

    private Proposition charger(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Proposition introuvable : " + id));
    }

    private PropositionResponse toResponse(Proposition proposition) {
        return new PropositionResponse(
                proposition.getId(),
                proposition.getPatientId(),
                proposition.getServiceCible(),
                proposition.getTitre(),
                proposition.getDescription(),
                proposition.getStatut(),
                proposition.getCreeLe(),
                proposition.getDecideLe(),
                proposition.getDecidePar());
    }
}
