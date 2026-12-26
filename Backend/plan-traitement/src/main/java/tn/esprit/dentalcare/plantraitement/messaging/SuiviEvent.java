package tn.esprit.dentalcare.plantraitement.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Copie locale du contrat JSON publié par suivi-postoperatoire : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SuiviEvent(String type, Long etapePlanId) {

    public static final String CICATRISATION_CONFIRMEE = "suivi.cicatrisation.confirmee";
}
