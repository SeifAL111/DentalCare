package tn.esprit.dentalcare.suivi.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumer RabbitMQ : une étape réalisée dans plan-traitement ouvre automatiquement un suivi
 * post-opératoire, si un protocole existe pour cet acte.
 */
@Component
public class EtapeRealiseeListener {

    private static final Logger log = LoggerFactory.getLogger(EtapeRealiseeListener.class);

    private final OuvertureSuivi ouverture;

    public EtapeRealiseeListener(OuvertureSuivi ouverture) {
        this.ouverture = ouverture;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void onEtapeRealisee(PlanEvent event) {
        if (event.acteCode() == null || event.etapeId() == null) {
            log.warn("[RabbitMQ] message incomplet ignoré : {}", event);
            return;
        }
        ouverture.ouvrir(event.patientId(), event.acteCode(), event.acteId(), event.etapeId());
    }
}
