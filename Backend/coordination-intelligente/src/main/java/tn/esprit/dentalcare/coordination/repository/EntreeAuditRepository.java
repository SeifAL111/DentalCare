package tn.esprit.dentalcare.coordination.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.coordination.domain.EntreeAudit;

import java.util.List;

public interface EntreeAuditRepository extends JpaRepository<EntreeAudit, Long> {

    List<EntreeAudit> findAllByOrderByHorodatageDesc();
}
