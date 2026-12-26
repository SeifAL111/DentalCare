package tn.esprit.dentalcare.agendaclinique.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;

/** Consumer RabbitMQ : la prothèse est prête, on peut donner le rendez-vous de pose au patient. */
@Component
public class LaboEventListener {

    private static final Logger log = LoggerFactory.getLogger(LaboEventListener.class);

    private final ActeAPlanifierService service;

    public LaboEventListener(ActeAPlanifierService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_LABO)
    public void onLaboEvent(LaboEvent event) {
        boolean marque = event.etapePlanId() != null && service.marquerProthesePrete(event.etapePlanId(), event.date());
        log.info("[RabbitMQ] prothèse prête (commande {}, étape {}) : {}", event.commandeId(), event.etapePlanId(),
                marque ? "acte marqué" : "aucun acte à planifier pour cette commande");
    }
}
