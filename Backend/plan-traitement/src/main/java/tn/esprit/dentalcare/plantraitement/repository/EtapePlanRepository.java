package tn.esprit.dentalcare.plantraitement.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.plantraitement.domain.EtapePlan;

public interface EtapePlanRepository extends JpaRepository<EtapePlan, Long> {
    List<EtapePlan> findByPlan_IdOrderByOrdreAsc(Long planId);

    Optional<EtapePlan> findByIdAndPlan_Id(Long id, Long planId);
}
