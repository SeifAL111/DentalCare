package tn.esprit.dentalcare.agendaclinique.messaging;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;

/**
 * Consumer RabbitMQ : quand un plan de traitement est accepté, l'agenda est prévenu qu'il
 * faudra réserver des rendez-vous pour ses actes. Ils sont enregistrés en base et listés par
 * {@code GET /api/rdv/a-planifier}.
 *
 * <p>plan-traitement n'attend pas l'agenda : si l'agenda est arrêté, le message reste dans la
 * queue et sera traité au redémarrage (découplage temporel).
 */
@Component
public class PlanAccepteListener {

    private static final Logger log = LoggerFactory.getLogger(PlanAccepteListener.class);

    private final ActeAPlanifierService service;

    public PlanAccepteListener(ActeAPlanifierService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void onPlanAccepte(PlanEvent event) {
        List<String> actes = event.actesPlanifies() == null ? List.of() : event.actesPlanifies();
        if (!service.enregistrer(event.planId(), event.patientId(), actes)) {
            log.info("[RabbitMQ] plan {} déjà reçu, message ignoré (idempotence)", event.planId());
            return;
        }
        log.info("[RabbitMQ] plan {} accepté pour le patient {} : {} acte(s) à planifier {}",
                event.planId(), event.patientId(), actes.size(), actes);
    }
}
