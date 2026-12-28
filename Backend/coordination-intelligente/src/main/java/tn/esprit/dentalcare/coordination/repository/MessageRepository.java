package tn.esprit.dentalcare.coordination.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.dentalcare.coordination.domain.Message;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByConversationIdOrderByEnvoyeLeAsc(Long conversationId);
}
