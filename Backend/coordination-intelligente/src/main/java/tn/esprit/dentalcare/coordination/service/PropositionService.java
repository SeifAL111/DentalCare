package tn.esprit.dentalcare.coordination.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.PlanPort;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.repository.PropositionRepository;
import tn.esprit.dentalcare.coordination.web.ResourceNotFoundException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PropositionService {

    private final PropositionRepository repository;
    private final AuditService auditService;
    private final AgendaPort agenda;
    private final PlanPort plans;
    private final NotificationService notifications;

    @Transactional
    public PropositionResponse creer(PropositionRequest request) {
        return proposer(Proposition.builder()
                .patientId(request.patientId().trim())
                .serviceCible(request.serviceCible().trim())
                .titre(request.titre().trim())
                .description(request.description().trim())
                .build());
    }

    /** Enregistre une proposition en attente. Appelée aussi par EvenementService, avec un type. */
    @Transactional
    public PropositionResponse proposer(Proposition proposition) {
        proposition.setStatut(StatutProposition.EN_ATTENTE);
        proposition.setCreeLe(LocalDateTime.now());
        Proposition saved = repository.save(proposition);
        auditService.enregistrer(
                "PROPOSITION_CREEE",
                "systeme",
                saved.getId(),
                null,
                saved.getRaison() == null ? saved.getTitre()
                        : saved.getTitre() + " (" + saved.getOrigine() + ") : " + saved.getRaison());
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
        if (decision == StatutProposition.APPROUVEE && proposition.getEtapesPlan() != null) {
            proposition.setResultat(creerLePlan(proposition)); // en cas d'erreur, la proposition reste EN_ATTENTE
        } else if (decision == StatutProposition.APPROUVEE && proposition.getType() != null) {
            proposition.setResultat(executer(proposition) + prevenirPatient(proposition)); // en cas d'erreur, la proposition reste EN_ATTENTE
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
                saved.getResultat() == null ? saved.getTitre() : saved.getTitre() + " : " + saved.getResultat());
        return toResponse(saved);
    }

    /** Un plan de traitement est une décision de soin : l'assistant ne peut pas l'approuver. */
    private String creerLePlan(Proposition proposition) {
        Authentication connecte = SecurityContextHolder.getContext().getAuthentication();
        if (connecte != null && connecte.getAuthorities().stream().anyMatch(r -> "ROLE_assistant".equals(r.getAuthority()))) {
            throw new AccessDeniedException("Seul un dentiste approuve un plan");
        }
        Long id = plans.creerBrouillon(proposition.getPatientId(), NoteCliniqueService.relire(proposition.getEtapesPlan()));
        return "Brouillon du plan n° " + id + " créé.";
    }

    /** Déplace vraiment le rendez-vous ; les autres types sont des actions faites par une personne. */
    private String executer(Proposition proposition) {
        if (proposition.getType() != TypeProposition.REPORTER_POSE) {
            return proposition.getType().getResultat();
        }
        agenda.deplacer(proposition.getRendezVousId(), proposition.getNouveauDebut(), proposition.getNouveauFauteuilId());
        return "Rendez-vous déplacé au " + proposition.getNouveauDebut().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm")) + ".";
    }

    /** Après l'action, pour ne jamais annoncer au patient un déplacement que l'agenda a refusé. */
    private String prevenirPatient(Proposition proposition) {
        if (proposition.getMessagePatient() == null) {
            return "";
        }
        return switch (notifications.prevenir(proposition.getPatientId(), proposition.getTitre(), proposition.getMessagePatient())) {
            case EMAIL_ENVOYE -> " Message envoyé au patient par e-mail.";
            case DANS_APPLICATION, EMAIL_ECHEC -> " Message écrit dans l'application, e-mail non envoyé.";
        };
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
                proposition.getDecidePar(),
                proposition.getType(),
                proposition.getResultat(),
                proposition.getOrigine(),
                proposition.getRaison(),
                proposition.getMessagePatient());
    }
}
