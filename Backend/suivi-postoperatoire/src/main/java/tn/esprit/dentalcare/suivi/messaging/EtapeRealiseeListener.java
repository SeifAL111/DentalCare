package tn.esprit.dentalcare.suivi.messaging;

import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.suivi.dto.SuiviRequest;
import tn.esprit.dentalcare.suivi.entity.Protocole;
import tn.esprit.dentalcare.suivi.repository.ProtocoleRepository;
import tn.esprit.dentalcare.suivi.repository.SuiviRepository;
import tn.esprit.dentalcare.suivi.service.SuiviService;

/**
 * Consumer RabbitMQ : une étape réalisée dans plan-traitement ouvre automatiquement un suivi
 * post-opératoire, si un protocole existe pour cet acte.
 *
 * <p>Un message peut être livré plusieurs fois : on vérifie qu'aucun suivi n'existe déjà pour
 * cette étape (traitement idempotent).
 */
@Component
public class EtapeRealiseeListener {

    private static final Logger log = LoggerFactory.getLogger(EtapeRealiseeListener.class);

    /** Codes du catalogue de plan-traitement → code du protocole de suivi correspondant. */
    private static final Map<String, String> ALIAS = Map.of("DEVIT", "DEVITALISATION");

    private final ProtocoleRepository protocoleRepository;
    private final SuiviRepository suiviRepository;
    private final SuiviService suiviService;

    public EtapeRealiseeListener(ProtocoleRepository protocoleRepository,
                                 SuiviRepository suiviRepository,
                                 SuiviService suiviService) {
        this.protocoleRepository = protocoleRepository;
        this.suiviRepository = suiviRepository;
        this.suiviService = suiviService;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void onEtapeRealisee(PlanEvent event) {
        if (event.acteCode() == null || event.etapeId() == null) {
            log.warn("[RabbitMQ] message incomplet ignoré : {}", event);
            return;
        }
        Optional<Protocole> protocole = protocoleRepository.findByActeCode(event.acteCode())
                .or(() -> Optional.ofNullable(ALIAS.get(event.acteCode()))
                        .flatMap(protocoleRepository::findByActeCode));
        if (protocole.isEmpty()) {
            log.info("[RabbitMQ] étape {} ({}) réalisée : aucun protocole de suivi pour cet acte",
                    event.etapeId(), event.acteCode());
            return;
        }
        boolean dejaOuvert = suiviRepository.findByPatientId(event.patientId()).stream()
                .anyMatch(s -> event.etapeId().equals(s.getActeId()));
        if (dejaOuvert) {
            log.info("[RabbitMQ] suivi déjà ouvert pour l'étape {}, message ignoré (idempotence)",
                    event.etapeId());
            return;
        }
        var suivi = suiviService.openSuivi(
                new SuiviRequest(event.patientId(), event.etapeId(), protocole.get().getId()));
        log.info("[RabbitMQ] suivi {} ouvert automatiquement pour le patient {} (acte {}, étape {})",
                suivi.getId(), event.patientId(), event.acteCode(), event.etapeId());
    }
}
