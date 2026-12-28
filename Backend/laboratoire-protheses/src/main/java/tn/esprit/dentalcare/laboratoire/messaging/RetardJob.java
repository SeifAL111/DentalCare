package tn.esprit.dentalcare.laboratoire.messaging;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.repository.CommandeProtheseRepository;
import tn.esprit.dentalcare.laboratoire.service.CommandeProtheseService;

/**
 * Toutes les 20 secondes : annonce une seule fois chaque commande en retard. Elle n'est marquée « signalée »
 * que si RabbitMQ a reçu le message ; sinon elle est retentée à la vérification suivante.
 * Chaque commande est verrouillée dans sa propre transaction : avec deux exemplaires du service, un seul l'annonce.
 */
@Component
public class RetardJob {

    private final CommandeProtheseService service;
    private final CommandeProtheseRepository repository;
    private final LaboEventPublisher publisher;
    private final TransactionTemplate transaction;
    private final int reportJours;

    public RetardJob(CommandeProtheseService service, CommandeProtheseRepository repository,
                     LaboEventPublisher publisher, PlatformTransactionManager transactionManager,
                     @Value("${labo.retards.report-jours:7}") int reportJours) {
        this.service = service;
        this.repository = repository;
        this.publisher = publisher;
        this.transaction = new TransactionTemplate(transactionManager);
        this.reportJours = reportJours;
    }

    @Scheduled(fixedDelayString = "${labo.retards.verification-ms:60000}",
            initialDelayString = "${labo.retards.verification-ms:60000}")
    public int verifierRetards() {
        int signalees = 0;
        for (CommandeProthese commande : service.listerCommandesEnRetard()) {
            if (commande.getRetardSignaleLe() == null
                    && Boolean.TRUE.equals(transaction.execute(etat -> annoncer(commande.getId())))) {
                signalees++;
            }
        }
        return signalees;
    }

    /** Vrai si cet exemplaire a annoncé le retard. Le verrou est gardé jusqu'à la fin de la transaction. */
    private boolean annoncer(Long commandeId) {
        CommandeProthese commande = repository.verrouillerSiRetardPasSignale(commandeId).orElse(null);
        if (commande == null
                || !publisher.publier(LaboEvent.enRetard(commande, LocalDate.now().plusDays(reportJours)))) {
            return false;
        }
        commande.setRetardSignaleLe(LocalDateTime.now());
        repository.save(commande);
        return true;
    }
}
