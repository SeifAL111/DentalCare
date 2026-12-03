package tn.esprit.dentalcare.coordination.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.coordination.domain.Conversation;

import java.util.List;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    List<Conversation> findAllByOrderByCreeLeDesc();
}
