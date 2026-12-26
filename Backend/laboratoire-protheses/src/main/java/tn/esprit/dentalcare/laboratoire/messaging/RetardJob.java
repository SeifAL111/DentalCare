package tn.esprit.dentalcare.laboratoire.messaging;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.repository.CommandeProtheseRepository;
import tn.esprit.dentalcare.laboratoire.service.CommandeProtheseService;

/**
 * Toutes les 20 secondes : annonce une seule fois chaque commande en retard. Elle n'est marquée « signalée »
 * que si RabbitMQ a reçu le message ; sinon elle est retentée à la vérification suivante.
 */
@Component
public class RetardJob {

    private final CommandeProtheseService service;
    private final CommandeProtheseRepository repository;
    private final LaboEventPublisher publisher;
    private final int reportJours;

    public RetardJob(CommandeProtheseService service, CommandeProtheseRepository repository,
                     LaboEventPublisher publisher, @Value("${labo.retards.report-jours:7}") int reportJours) {
        this.service = service;
        this.repository = repository;
        this.publisher = publisher;
        this.reportJours = reportJours;
    }

    @Scheduled(fixedDelayString = "${labo.retards.verification-ms:60000}",
            initialDelayString = "${labo.retards.verification-ms:60000}")
    public int verifierRetards() {
        int signalees = 0;
        for (CommandeProthese commande : service.listerCommandesEnRetard()) {
            if (commande.getRetardSignaleLe() == null
                    && publisher.publier(LaboEvent.enRetard(commande, LocalDate.now().plusDays(reportJours)))) {
                commande.setRetardSignaleLe(LocalDateTime.now());
                repository.save(commande);
                signalees++;
            }
        }
        return signalees;
    }
}
