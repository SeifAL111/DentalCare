package tn.esprit.dentalcare.agendaclinique.messaging;

import java.time.LocalDateTime;

/** Message {@code agenda.reservation.refusee} : les séances d'un plan n'ont pas pu être réservées (Saga). */
public record ReservationRefusee(String type, Long planId, String patientId, String motif, LocalDateTime date) {

    public static final String TYPE = "agenda.reservation.refusee";

    public ReservationRefusee(Long planId, String patientId, String motif) {
        this(TYPE, planId, patientId, motif, LocalDateTime.now());
    }
}
