package tn.esprit.dentalcare.agendaclinique.messaging;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;

/**
 * Consumer RabbitMQ : l'agenda suit les plans de traitement pour savoir quels actes attendent un
 * rendez-vous. Ils sont enregistrés en base et listés par {@code GET /api/rdv/a-planifier}.
 *
 * <p>plan-traitement n'attend pas l'agenda : si l'agenda est arrêté, les messages restent dans la
 * queue et seront traités au redémarrage, dans l'ordre (découplage temporel).
 */
@Component
public class PlanEventListener {

    private static final Logger log = LoggerFactory.getLogger(PlanEventListener.class);

    private final ActeAPlanifierService service;

    public PlanEventListener(ActeAPlanifierService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void onPlanEvent(PlanEvent event) {
        switch (event.type()) {
            case PlanEvent.PLAN_ACCEPTE -> planAccepte(event);
            case PlanEvent.ETAPE_REALISEE -> log.info("[RabbitMQ] plan {} : étape {} ({}) réalisée, {} acte retiré de la liste",
                    event.planId(), event.etapeId(), event.acteCode(),
                    service.realiser(event.planId(), event.etapeId(), event.acteCode()) ? 1 : 0);
            case PlanEvent.PLAN_ABANDONNE -> log.info("[RabbitMQ] plan {} abandonné, {} acte(s) retiré(s) de la liste",
                    event.planId(), service.annuler(event.planId()));
            case PlanEvent.ACCEPTATION_ANNULEE -> log.info("[RabbitMQ] acceptation du plan {} annulée : {} rendez-vous annulé(s)",
                    event.planId(), service.annulerAcceptation(event.planId()));
            default -> log.warn("[RabbitMQ] événement inconnu ignoré : {}", event.type());
        }
    }

    private void planAccepte(PlanEvent event) {
        List<EtapePlanifiee> etapes = etapes(event);
        if (!service.enregistrer(event.planId(), event.patientId(), etapes)) {
            log.info("[RabbitMQ] plan {} déjà reçu, message ignoré (idempotence)", event.planId());
            return;
        }
        log.info("[RabbitMQ] plan {} accepté pour le patient {} : {} acte(s) à planifier {}",
                event.planId(), event.patientId(), etapes.size(), event.actesPlanifies());
    }

    /** Un ancien message ne contient que les codes des actes. */
    private static List<EtapePlanifiee> etapes(PlanEvent event) {
        if (event.etapesPlanifiees() != null) {
            return event.etapesPlanifiees();
        }
        List<String> actes = event.actesPlanifies() == null ? List.of() : event.actesPlanifies();
        return actes.stream().map(code -> new EtapePlanifiee(null, code)).toList();
    }
}
