package tn.esprit.dentalcare.coordination.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Copie locale du contrat JSON publié par agenda-clinique. {@code patientOffre} null = aucune offre. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AgendaEvent(
        String type,
        Long rendezVousId,
        String acteCode,
        LocalDateTime debut,
        String patientOffre,
        LocalDateTime offreExpireLe,
        LocalDateTime date) {

    public static final String CRENEAU_LIBERE = "creneau.libere";
}
