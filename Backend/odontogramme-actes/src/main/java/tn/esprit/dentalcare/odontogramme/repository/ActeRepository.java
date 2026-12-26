package tn.esprit.dentalcare.odontogramme.repository;

import org.springframework.data.repository.Repository;
import tn.esprit.dentalcare.odontogramme.domain.Acte;

import java.util.List;
import java.util.Optional;

/**
 * Acts are part of the medical record: create and read only, no delete.
 */
public interface ActeRepository extends Repository<Acte, Long> {

    Acte save(Acte acte);

    Optional<Acte> findById(Long id);

    long count();

    /** The last acts of the clinic, for the acts page. */
    List<Acte> findTop50ByOrderByIdDesc();

    /** Acts of a patient, most recent first. */
    List<Acte> findByPatientIdOrderByDateDescIdDesc(String patientId);
}
