package tn.esprit.dentalcare.agendaclinique.messaging;

import java.time.LocalDateTime;
import tn.esprit.dentalcare.agendaclinique.domain.OffreCreneau;
import tn.esprit.dentalcare.agendaclinique.domain.RendezVous;

/**
 * Message publié par l'agenda : {@code creneau.libere}, quand un rendez-vous est annulé ou déplacé.
 * {@code patientOffre} est le patient de la liste d'attente qui reçoit l'offre, ou null s'il n'y en a pas.
 */
public record AgendaEvent(
        String type,
        Long rendezVousId,
        String acteCode,
        LocalDateTime debut,
        String patientOffre,
        LocalDateTime offreExpireLe,
        LocalDateTime date) {

    public static final String CRENEAU_LIBERE = "creneau.libere";

    public static AgendaEvent creneauLibere(RendezVous libere, OffreCreneau offre) {
        return new AgendaEvent(CRENEAU_LIBERE, libere.getId(), libere.getActeCode(), libere.getDebut(),
                offre == null ? null : offre.getInscription().getPatientId(),
                offre == null ? null : offre.getExpireLe(),
                LocalDateTime.now());
    }
}
