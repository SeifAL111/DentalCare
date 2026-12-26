package tn.esprit.dentalcare.agendaclinique.service;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.agendaclinique.domain.ActeAPlanifier;
import tn.esprit.dentalcare.agendaclinique.domain.StatutRdv;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ActeAPlanifierResponse;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.agendaclinique.repository.ActeAPlanifierRepository;
import tn.esprit.dentalcare.agendaclinique.repository.RendezVousRepository;

/** Actes des plans acceptés qui attendent un rendez-vous. */
@Service
public class ActeAPlanifierService {

    private static final List<StatutRdv> RDV_PRIS = List.of(StatutRdv.CONFIRME, StatutRdv.TERMINE);

    private final ActeAPlanifierRepository repository;
    private final RendezVousRepository rendezVousRepository;

    public ActeAPlanifierService(ActeAPlanifierRepository repository, RendezVousRepository rendezVousRepository) {
        this.repository = repository;
        this.rendezVousRepository = rendezVousRepository;
    }

    /** Enregistre les actes du plan. Renvoie false si ce plan a déjà été reçu (message livré deux fois). */
    @Transactional
    public boolean enregistrer(Long planId, String patientId, List<EtapePlanifiee> etapes) {
        if (repository.existsByPlanId(planId)) {
            return false;
        }
        repository.saveAll(etapes.stream()
                .map(e -> new ActeAPlanifier(planId, patientId, e.acteCode(), e.etapeId()))
                .toList());
        return true;
    }

    /**
     * L'étape est faite : son acte n'attend plus de rendez-vous. La ligne est gardée avec son statut,
     * sinon un « plan accepté » livré deux fois la recréerait. Renvoie false si rien n'a changé.
     */
    @Transactional
    public boolean realiser(Long planId, Long etapeId, String acteCode) {
        List<ActeAPlanifier> actes = repository.findByPlanIdOrderByIdAsc(planId);
        Optional<ActeAPlanifier> acte = actes.stream().filter(a -> etapeId.equals(a.getEtapeId())).findFirst()
                // Ancienne ligne sans étape : on prend un seul acte du même code
                .or(() -> actes.stream()
                        .filter(a -> a.getEtapeId() == null && a.estAPlanifier() && a.getActeCode().equals(acteCode))
                        .findFirst());
        if (acte.isEmpty() || !acte.get().estAPlanifier()) {
            return false;
        }
        acte.get().realiser(etapeId);
        return true;
    }

    /** Plan abandonné : ses actes restants ne sont plus proposés. Les rendez-vous déjà pris ne changent pas. */
    @Transactional
    public int annuler(Long planId) {
        List<ActeAPlanifier> restants = repository.findByPlanIdOrderByIdAsc(planId).stream()
                .filter(ActeAPlanifier::estAPlanifier).toList();
        restants.forEach(ActeAPlanifier::annuler);
        return restants.size();
    }

    /** Actes encore à faire, sans rendez-vous. */
    @Transactional(readOnly = true)
    public List<ActeAPlanifierResponse> lister() {
        return repository.findAllByOrderByPlanIdDescIdAsc().stream()
                .filter(acte -> acte.estAPlanifier() && !aUnRendezVous(acte))
                .map(ActeAPlanifierResponse::from)
                .toList();
    }

    /** Par l'étape quand elle est connue des deux côtés, sinon par le patient et l'acte, après l'acceptation. */
    private boolean aUnRendezVous(ActeAPlanifier acte) {
        if (acte.getEtapeId() == null) {
            return rendezVousRepository.existsByPatientIdAndActeCodeAndCreeLeAfterAndStatutIn(
                    acte.getPatientId(), acte.getActeCode(), acte.getRecuLe(), RDV_PRIS);
        }
        return rendezVousRepository.existsByEtapePlanIdAndStatutIn(acte.getEtapeId(), RDV_PRIS)
                || rendezVousRepository.existsByPatientIdAndActeCodeAndEtapePlanIdIsNullAndCreeLeAfterAndStatutIn(
                        acte.getPatientId(), acte.getActeCode(), acte.getRecuLe(), RDV_PRIS);
    }
}
