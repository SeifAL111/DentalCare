package tn.esprit.dentalcare.agendaclinique.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Copie locale du contrat JSON publié par suivi-postoperatoire : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SuiviEvent(String type, Long suiviId, String patientId, String motif) {

    public static final String COMPLICATION_SUSPECTEE = "suivi.complication.suspectee";
}
