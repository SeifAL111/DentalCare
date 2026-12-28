package tn.esprit.dentalcare.plantraitement.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;

/** Copie locale du contrat JSON publié par odontogramme-actes (aucun code partagé entre services). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActeEvent(
        String type,
        Long acteId,
        String patientId,
        String typeActe,
        Integer dent,
        Long etapePlanId,
        LocalDateTime date) {

    public static final String ACTE_REALISE = "acte.realise";
}
