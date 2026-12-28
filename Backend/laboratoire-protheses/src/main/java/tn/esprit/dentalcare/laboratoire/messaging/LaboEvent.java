package tn.esprit.dentalcare.laboratoire.messaging;

import java.time.LocalDate;
import java.time.LocalDateTime;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;

/**
 * Message publié par le laboratoire sur RabbitMQ. Le même format JSON sert pour trois faits :
 * <ul>
 *   <li>{@code prothese.prete} : la prothèse est terminée ;</li>
 *   <li>{@code prothese.en.retard} : la date promise est dépassée ({@code nouvelleDate} = date estimée) ;</li>
 *   <li>{@code prothese.commande.refusee} : aucun laboratoire n'accepte la commande d'un plan.</li>
 * </ul>
 */
public record LaboEvent(
        String type,
        Long commandeId,
        Long planId,
        Long etapePlanId,
        String patientId,
        String typeProthese,
        LocalDate datePromesse,
        LocalDate nouvelleDate,
        String motif,
        LocalDateTime date) {

    public static final String PROTHESE_PRETE = "prothese.prete";
    public static final String PROTHESE_EN_RETARD = "prothese.en.retard";
    public static final String COMMANDE_REFUSEE = "prothese.commande.refusee";

    public static LaboEvent prete(CommandeProthese c) {
        return new LaboEvent(PROTHESE_PRETE, c.getId(), c.getPlanId(), c.getEtapePlanId(), c.getPatientId(),
                c.getTypeProthese(), c.getDatePromesse(), null, null, LocalDateTime.now());
    }

    public static LaboEvent enRetard(CommandeProthese c, LocalDate nouvelleDate) {
        return new LaboEvent(PROTHESE_EN_RETARD, c.getId(), c.getPlanId(), c.getEtapePlanId(), c.getPatientId(),
                c.getTypeProthese(), c.getDatePromesse(), nouvelleDate, null, LocalDateTime.now());
    }

    public static LaboEvent refusee(Long planId, String patientId, String motif) {
        return new LaboEvent(COMMANDE_REFUSEE, null, planId, null, patientId,
                null, null, null, motif, LocalDateTime.now());
    }
}
