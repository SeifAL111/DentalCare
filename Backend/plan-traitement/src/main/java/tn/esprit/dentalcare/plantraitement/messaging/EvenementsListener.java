package tn.esprit.dentalcare.plantraitement.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.plantraitement.service.PlanTraitementService;
import tn.esprit.dentalcare.plantraitement.web.ApiException;

/**
 * Consumer RabbitMQ : le plan réagit à ce qui se passe dans quatre autres services.
 *
 * <p>Un message peut arriver deux fois, ou ne plus correspondre à l'état du plan. Dans ce cas le
 * service métier refuse (ApiException) ou répond false : on journalise et le message est terminé.
 */
@Component
public class EvenementsListener {

    private static final Logger log = LoggerFactory.getLogger(EvenementsListener.class);

    private final PlanTraitementService service;

    public EvenementsListener(PlanTraitementService service) {
        this.service = service;
    }

    /** Odontogramme : l'acte est fait, donc l'étape du plan est réalisée et facturée. */
    @RabbitListener(queues = RabbitMQConfig.QUEUE_ACTES)
    public void onActeRealise(ActeEvent event) {
        if (event.etapePlanId() == null) {
            log.info("[RabbitMQ] acte {} sans étape de plan : rien à faire", event.acteId());
            return;
        }
        try {
            service.realiserDepuisActe(event.etapePlanId(), event.patientId(), event.typeActe(), event.acteId());
            log.info("[RabbitMQ] acte {} : étape {} réalisée et facturée", event.acteId(), event.etapePlanId());
        } catch (ApiException refus) {
            log.warn("[RabbitMQ] acte {} ignoré pour l'étape {} : {}",
                    event.acteId(), event.etapePlanId(), refus.getMessage());
        }
    }

    /** Laboratoire : aucune commande possible, on annule l'acceptation (compensation de la Saga). */
    @RabbitListener(queues = RabbitMQConfig.QUEUE_LABO)
    public void onLaboEvent(LaboEvent event) {
        boolean annulee = service.refuserParLaboratoire(event.planId(), event.motif());
        log.warn("[RabbitMQ] plan {} : commande refusée par le laboratoire ({}), acceptation {}",
                event.planId(), event.motif(), annulee ? "annulée" : "conservée");
    }

    /** Agenda : les séances n'ont pas pu être réservées, on annule aussi l'acceptation (Saga). */
    @RabbitListener(queues = RabbitMQConfig.QUEUE_AGENDA)
    public void onAgendaEvent(AgendaEvent event) {
        boolean annulee = service.refuserParAgenda(event.planId(), event.motif());
        log.warn("[RabbitMQ] plan {} : séances refusées par l'agenda ({}), acceptation {}",
                event.planId(), event.motif(), annulee ? "annulée" : "conservée");
    }

    /** Suivi : la cicatrisation est confirmée, l'étape suivante peut se faire. */
    @RabbitListener(queues = RabbitMQConfig.QUEUE_SUIVI)
    public void onSuiviEvent(SuiviEvent event) {
        boolean debloquee = event.etapePlanId() != null && service.confirmerCicatrisation(event.etapePlanId());
        log.info("[RabbitMQ] cicatrisation confirmée après l'étape {} : {}", event.etapePlanId(),
                debloquee ? "étape suivante débloquée" : "aucune étape en attente");
    }
}
