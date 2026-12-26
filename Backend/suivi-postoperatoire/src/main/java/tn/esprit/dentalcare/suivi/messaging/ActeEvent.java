package tn.esprit.dentalcare.suivi.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Copie locale du contrat JSON publié par odontogramme-actes : seulement les champs utiles ici. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActeEvent(String type, Long acteId, String patientId, String typeActe, Long etapePlanId) {

    public static final String ACTE_REALISE = "acte.realise";
}
