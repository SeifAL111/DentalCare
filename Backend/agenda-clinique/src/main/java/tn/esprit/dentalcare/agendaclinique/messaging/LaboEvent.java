package tn.esprit.dentalcare.agendaclinique.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Copie locale du contrat JSON publié par laboratoire-protheses : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LaboEvent(String type, Long commandeId, Long etapePlanId, LocalDateTime date) {

    public static final String PROTHESE_PRETE = "prothese.prete";
}
