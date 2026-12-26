package tn.esprit.dentalcare.agendaclinique.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.agendaclinique.domain.ActeAPlanifier;
import tn.esprit.dentalcare.agendaclinique.domain.StatutRdv;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ActeAPlanifierResponse;
import tn.esprit.dentalcare.agendaclinique.repository.ActeAPlanifierRepository;
import tn.esprit.dentalcare.agendaclinique.repository.RendezVousRepository;

/** Actes des plans acceptés qui attendent un rendez-vous. */
@Service
public class ActeAPlanifierService {

    private final ActeAPlanifierRepository repository;
    private final RendezVousRepository rendezVousRepository;

    public ActeAPlanifierService(ActeAPlanifierRepository repository, RendezVousRepository rendezVousRepository) {
        this.repository = repository;
        this.rendezVousRepository = rendezVousRepository;
    }

    /** Enregistre les actes du plan. Renvoie false si ce plan a déjà été reçu (message livré deux fois). */
    @Transactional
    public boolean enregistrer(Long planId, String patientId, List<String> actes) {
        if (repository.existsByPlanId(planId)) {
            return false;
        }
        repository.saveAll(actes.stream().map(acte -> new ActeAPlanifier(planId, patientId, acte)).toList());
        return true;
    }

    /** Un acte disparaît de la liste dès que le patient a un rendez-vous pris pour cet acte après l'acceptation. */
    @Transactional(readOnly = true)
    public List<ActeAPlanifierResponse> lister() {
        return repository.findAllByOrderByPlanIdDescIdAsc().stream()
                .filter(acte -> !rendezVousRepository.existsByPatientIdAndActeCodeAndCreeLeAfterAndStatutIn(
                        acte.getPatientId(), acte.getActeCode(), acte.getRecuLe(),
                        List.of(StatutRdv.CONFIRME, StatutRdv.TERMINE)))
                .map(ActeAPlanifierResponse::from)
                .toList();
    }
}
