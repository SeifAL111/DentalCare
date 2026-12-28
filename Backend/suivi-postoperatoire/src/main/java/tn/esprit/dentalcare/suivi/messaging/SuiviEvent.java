package tn.esprit.dentalcare.suivi.messaging;

import java.time.LocalDateTime;
import tn.esprit.dentalcare.suivi.entity.Suivi;

/**
 * Message publié par le suivi sur RabbitMQ. Le même format JSON sert pour quatre faits :
 * <ul>
 *   <li>{@code suivi.complication.suspectee} : une réponse atteint le seuil d'alerte ({@code motif}) ;</li>
 *   <li>{@code suivi.patient.sans.reponse} : aucune réponse au contrôle prévu ({@code jour}) ;</li>
 *   <li>{@code suivi.controle.prevu} : c'est le jour d'un contrôle ({@code jour}), le patient reçoit un rappel ;</li>
 *   <li>{@code suivi.cicatrisation.confirmee} : le dentiste a clôturé le suivi.</li>
 * </ul>
 */
public record SuiviEvent(
        String type,
        Long suiviId,
        Long acteId,
        Long etapePlanId,
        String patientId,
        String acteCode,
        Integer jour,
        String motif,
        LocalDateTime date) {

    public static final String COMPLICATION_SUSPECTEE = "suivi.complication.suspectee";
    public static final String PATIENT_SANS_REPONSE = "suivi.patient.sans.reponse";
    public static final String CONTROLE_PREVU = "suivi.controle.prevu";
    public static final String CICATRISATION_CONFIRMEE = "suivi.cicatrisation.confirmee";

    public static SuiviEvent de(String type, Suivi suivi, Integer jour, String motif) {
        return new SuiviEvent(type, suivi.getId(), suivi.getActeId(), suivi.getEtapePlanId(), suivi.getPatientId(),
                suivi.getProtocole().getActeCode(), jour, motif, LocalDateTime.now());
    }
}
