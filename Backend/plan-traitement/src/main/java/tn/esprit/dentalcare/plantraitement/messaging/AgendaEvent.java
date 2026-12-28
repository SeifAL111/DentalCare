package tn.esprit.dentalcare.plantraitement.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Copie locale du contrat JSON publié par agenda-clinique : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AgendaEvent(String type, Long planId, String motif) {

    public static final String RESERVATION_REFUSEE = "agenda.reservation.refusee";
}
