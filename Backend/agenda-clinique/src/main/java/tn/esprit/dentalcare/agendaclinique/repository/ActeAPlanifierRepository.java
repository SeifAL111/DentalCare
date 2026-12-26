package tn.esprit.dentalcare.agendaclinique.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.agendaclinique.domain.ActeAPlanifier;

public interface ActeAPlanifierRepository extends JpaRepository<ActeAPlanifier, Long> {

    boolean existsByPlanId(Long planId);

    List<ActeAPlanifier> findByEtapeId(Long etapeId);

    List<ActeAPlanifier> findByPlanIdOrderByIdAsc(Long planId);

    List<ActeAPlanifier> findAllByOrderByPlanIdDescIdAsc();
}
