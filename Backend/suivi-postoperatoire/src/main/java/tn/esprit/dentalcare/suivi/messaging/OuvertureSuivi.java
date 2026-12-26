package tn.esprit.dentalcare.suivi.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.suivi.service.SuiviService;

/**
 * Un acte = un seul suivi, même s'il est annoncé deux fois (par l'odontogramme et par le plan).
 *
 * <p>Les deux événements arrivent dans deux queues, donc peut-être au même moment. {@code synchronized}
 * les traite l'un après l'autre : le deuxième voit le suivi ouvert par le premier.
 */
@Component
public class OuvertureSuivi {

    private static final Logger log = LoggerFactory.getLogger(OuvertureSuivi.class);

    private final SuiviService suiviService;

    public OuvertureSuivi(SuiviService suiviService) {
        this.suiviService = suiviService;
    }

    public synchronized void ouvrir(String patientId, String acteCode, Long acteId, Long etapePlanId) {
        boolean ouvert = suiviService.ouvrirUneFois(patientId, acteCode, acteId, etapePlanId);
        log.info("[RabbitMQ] {} pour le patient {} (acte {}, étape {}) : {}", acteCode, patientId, acteId, etapePlanId,
                ouvert ? "suivi ouvert automatiquement" : "suivi déjà ouvert, ou aucun protocole pour cet acte");
    }
}
