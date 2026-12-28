package tn.esprit.dentalcare.coordination.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Copie locale du contrat JSON publié par laboratoire-protheses : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LaboEvent(
        String type,
        Long commandeId,
        Long etapePlanId,
        String patientId,
        String typeProthese,
        LocalDate datePromesse,
        LocalDate nouvelleDate,
        LocalDateTime date) {

    public static final String PROTHESE_PRETE = "prothese.prete";
    public static final String PROTHESE_EN_RETARD = "prothese.en.retard";
}
