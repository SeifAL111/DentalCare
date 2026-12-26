package tn.esprit.dentalcare.coordination.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.coordination.domain.Conversation;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findFirstByPatientIdOrderByCreeLeDesc(String patientId);

    List<Conversation> findAllByOrderByCreeLeDesc();
}
