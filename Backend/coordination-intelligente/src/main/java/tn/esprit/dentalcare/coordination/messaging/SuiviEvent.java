package tn.esprit.dentalcare.coordination.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Copie locale du contrat JSON publié par suivi-postoperatoire : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SuiviEvent(String type, Long suiviId, String patientId, Integer jour, String motif, LocalDateTime date) {

    public static final String COMPLICATION_SUSPECTEE = "suivi.complication.suspectee";
    public static final String PATIENT_SANS_REPONSE = "suivi.patient.sans.reponse";
    public static final String CONTROLE_PREVU = "suivi.controle.prevu";
}
