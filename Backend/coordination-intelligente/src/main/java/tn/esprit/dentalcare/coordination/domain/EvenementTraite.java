package tn.esprit.dentalcare.coordination.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Mémoire des messages RabbitMQ déjà traités : un message livré deux fois n'agit qu'une fois (idempotence). */
@Entity
@Table(name = "evenement_traite")
public class EvenementTraite {

    /** type|identifiant|date du message. */
    @Id
    private String cle;

    private LocalDateTime traiteLe;

    protected EvenementTraite() {
    }

    public EvenementTraite(String cle) {
        this.cle = cle;
        this.traiteLe = LocalDateTime.now();
    }
}
