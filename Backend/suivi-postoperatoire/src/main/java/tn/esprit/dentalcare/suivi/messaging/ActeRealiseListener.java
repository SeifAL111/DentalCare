package tn.esprit.dentalcare.suivi.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumer RabbitMQ : un acte enregistré dans l'odontogramme ouvre un suivi.
 *
 * <p>L'odontogramme appelle déjà le suivi par OpenFeign. L'événement sert quand le suivi était arrêté à ce
 * moment-là : le message a attendu dans la queue, et le suivi est ouvert au redémarrage.
 */
@Component
public class ActeRealiseListener {

    private final OuvertureSuivi ouverture;

    public ActeRealiseListener(OuvertureSuivi ouverture) {
        this.ouverture = ouverture;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_ACTES)
    public void onActeRealise(ActeEvent event) {
        ouverture.ouvrir(event.patientId(), event.typeActe(), event.acteId(), event.etapePlanId());
    }
}
