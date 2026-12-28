package tn.esprit.dentalcare.odontogramme.messaging;

import java.time.LocalDateTime;
import tn.esprit.dentalcare.odontogramme.domain.Acte;

/**
 * Message publié sur RabbitMQ quand un acte est enregistré ({@code acte.realise}).
 * Consommateurs : plan-traitement (l'étape est faite) et suivi-postoperatoire (ouverture du suivi).
 * {@code etapePlanId} est null pour un acte fait en dehors d'un plan de traitement.
 */
public record ActeEvent(
        String type,
        Long acteId,
        String patientId,
        String typeActe,
        Integer dent,
        Long etapePlanId,
        LocalDateTime date) {

    public static final String ACTE_REALISE = "acte.realise";

    public static ActeEvent realise(Acte acte) {
        return new ActeEvent(ACTE_REALISE, acte.getId(), acte.getPatientId(), acte.getTypeActe().name(),
                acte.getDent(), acte.getEtapePlanId(), acte.getDate());
    }
}
