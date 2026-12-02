package tn.esprit.dentalcare.odontogramme.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.odontogramme.domain.Ordonnance;

import java.util.List;

public interface OrdonnanceRepository extends JpaRepository<Ordonnance, Long> {

    /** Prescriptions of a patient, most recent first. */
    List<Ordonnance> findByPatientIdOrderByDateDescIdDesc(String patientId);
}
