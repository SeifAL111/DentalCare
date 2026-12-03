package tn.esprit.dentalcare.coordination.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;

import java.util.List;

public interface PropositionRepository extends JpaRepository<Proposition, Long> {

    List<Proposition> findByStatutOrderByCreeLeDesc(StatutProposition statut);

    List<Proposition> findAllByOrderByCreeLeDesc();
}
