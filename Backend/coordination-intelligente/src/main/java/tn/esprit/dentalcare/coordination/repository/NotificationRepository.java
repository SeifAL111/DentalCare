package tn.esprit.dentalcare.coordination.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.coordination.domain.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findAllByOrderByCreeLeDesc();

    List<Notification> findByPatientIdOrderByCreeLeDesc(String patientId);
}
