package tn.esprit.dentalcare.agendaclinique.messaging;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumer RabbitMQ : quand un plan de traitement est accepté, l'agenda est prévenu qu'il
 * faudra réserver des rendez-vous pour ses actes.
 *
 * <p>plan-traitement n'attend pas l'agenda : si l'agenda est arrêté, le message reste dans la
 * queue et sera traité au redémarrage (découplage temporel).
 */
@Component
public class PlanAccepteListener {

    private static final Logger log = LoggerFactory.getLogger(PlanAccepteListener.class);

    /** Plans acceptés reçus, par identifiant (évite de traiter deux fois le même message). */
    private final Map<Long, List<String>> plansAPlanifier = new ConcurrentHashMap<>();

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void onPlanAccepte(PlanEvent event) {
        List<String> actes = event.actesPlanifies() == null ? List.of() : event.actesPlanifies();
        if (plansAPlanifier.putIfAbsent(event.planId(), actes) != null) {
            log.info("[RabbitMQ] plan {} déjà reçu, message ignoré (idempotence)", event.planId());
            return;
        }
        log.info("[RabbitMQ] plan {} accepté pour le patient {} : {} acte(s) à planifier {}",
                event.planId(), event.patientId(), actes.size(), actes);
    }
}
