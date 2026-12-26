package tn.esprit.dentalcare.plantraitement.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Copie locale du contrat JSON publié par laboratoire-protheses : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LaboEvent(String type, Long planId, String motif) {

    public static final String COMMANDE_REFUSEE = "prothese.commande.refusee";
}
