package tn.esprit.dentalcare.laboratoire.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.laboratoire.service.CommandeProtheseService;

/**
 * Consumer RabbitMQ : un plan accepté crée les commandes de prothèses, un plan abandonné (ou dont
 * l'acceptation est annulée) annule celles qui ne sont pas encore en fabrication.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlanEventListener {

    private final CommandeProtheseService service;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_PLANS)
    public void onPlanEvent(PlanEvent event) {
        switch (event.type()) {
            case PlanEvent.PLAN_ACCEPTE -> log.info("[RabbitMQ] plan {} accepté : {} commande(s) créée(s)",
                    event.planId(), service.commanderPourPlan(event));
            case PlanEvent.PLAN_ABANDONNE, PlanEvent.ACCEPTATION_ANNULEE -> log.info(
                    "[RabbitMQ] {} pour le plan {} : {} commande(s) annulée(s)",
                    event.type(), event.planId(), service.annulerPourPlan(event.planId()));
            default -> log.warn("[RabbitMQ] événement inconnu ignoré : {}", event.type());
        }
    }
}
