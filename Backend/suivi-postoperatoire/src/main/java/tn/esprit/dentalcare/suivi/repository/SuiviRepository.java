package tn.esprit.dentalcare.suivi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.dentalcare.suivi.entity.StatutSuivi;
import tn.esprit.dentalcare.suivi.entity.Suivi;

import java.util.List;
import java.util.Optional;

@Repository
public interface SuiviRepository extends JpaRepository<Suivi, Long> {
    List<Suivi> findAllByOrderByIdDesc();

    boolean existsByProtocoleId(Long protocoleId);
    List<Suivi> findByPatientId(String patientId);
    Optional<Suivi> findFirstByPatientIdAndActeId(String patientId, Long acteId);
    Optional<Suivi> findFirstByEtapePlanId(Long etapePlanId);
    List<Suivi> findByStatut(StatutSuivi statut);
}
