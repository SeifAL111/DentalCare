package tn.esprit.dentalcare.odontogramme.repository;

import org.springframework.data.repository.Repository;
import tn.esprit.dentalcare.odontogramme.domain.EvenementDentaire;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Append-only repository: it extends the bare Repository interface instead of
 * JpaRepository, so only the methods declared here exist. There is no delete
 * and no way to update an event through this repository.
 *
 * Events are always returned in replay order: date, then id. The id breaks the
 * tie when two events on the same tooth have the same date.
 */
public interface EvenementDentaireRepository extends Repository<EvenementDentaire, Long> {

    EvenementDentaire save(EvenementDentaire evenement);

    long count();

    /** History of one tooth, oldest first. */
    List<EvenementDentaire> findByPatientIdAndDentOrderByDateAscIdAsc(String patientId, Integer dent);

    /** All events of a patient, oldest first. */
    List<EvenementDentaire> findByPatientIdOrderByDateAscIdAsc(String patientId);

    /** All events of a patient up to a date (included), for the odontogram at that date. */
    List<EvenementDentaire> findByPatientIdAndDateLessThanEqualOrderByDateAscIdAsc(
            String patientId, LocalDateTime date);

    /** Events produced by one act. */
    List<EvenementDentaire> findByActeIdOrderByDateAscIdAsc(Long acteId);
}
