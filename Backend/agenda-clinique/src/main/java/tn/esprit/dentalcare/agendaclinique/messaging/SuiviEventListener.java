package tn.esprit.dentalcare.agendaclinique.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.agendaclinique.service.RendezVousService;
import tn.esprit.dentalcare.agendaclinique.web.ApiException;

/** Consumer RabbitMQ : une complication suspectée réserve le premier créneau d'urgence libre. */
@Component
public class SuiviEventListener {

    private static final Logger log = LoggerFactory.getLogger(SuiviEventListener.class);

    private final RendezVousService service;

    public SuiviEventListener(RendezVousService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_SUIVI)
    public void onSuiviEvent(SuiviEvent event) {
        try {
            boolean reserve = service.reserverUrgencePourSuivi(event.suiviId(), event.patientId(), event.motif());
            log.info("[RabbitMQ] complication du suivi {} : {}", event.suiviId(),
                    reserve ? "créneau d'urgence réservé" : "urgence déjà réservée, message ignoré (idempotence)");
        } catch (ApiException plein) {
            // Réessayer ne servirait à rien : l'alerte reste visible dans « Suivis en alerte »
            log.warn("[RabbitMQ] complication du suivi {} sans créneau d'urgence : {}", event.suiviId(), plein.getMessage());
        }
    }
}
