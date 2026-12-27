package tn.esprit.dentalcare.coordination.client;

import feign.FeignException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

/** Appels OpenFeign vers l'agenda, protégés par un disjoncteur (voir ClientsFeignConfig). */
@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class AgendaFeign implements AgendaPort {

    private static final Logger log = LoggerFactory.getLogger(AgendaFeign.class);
    private static final int JOURS_DE_RECHERCHE = 14;

    private final AgendaClient client;
    private final CircuitBreaker disjoncteur;

    public AgendaFeign(AgendaClient client, CircuitBreakerFactory<?, ?> disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.create("agenda-clinique");
    }

    @Override
    public Optional<RendezVous> rendezVousDeLEtape(String patientId, Long etapePlanId) {
        if (etapePlanId == null) {
            return Optional.empty(); // commande faite en dehors d'un plan
        }
        return prochain(patientId, r -> etapePlanId.equals(r.etapePlanId()));
    }

    @Override
    public Optional<RendezVous> prochainRendezVous(String patientId) {
        return prochain(patientId, r -> true);
    }

    private Optional<RendezVous> prochain(String patientId, Predicate<AgendaClient.Rdv> filtre) {
        return appeler(() -> client.rendezVous(patientId)).stream()
                .filter(filtre)
                .filter(r -> "CONFIRME".equals(r.statut()))
                .filter(r -> r.debut().isAfter(LocalDateTime.now()))
                .min(Comparator.comparing(AgendaClient.Rdv::debut))
                .map(r -> new RendezVous(r.id(), r.acteCode(), r.debut(), r.praticienId()));
    }

    @Override
    public Optional<Creneau> premierCreneau(String acteCode, String praticienId, LocalDate aPartirDu) {
        return creneauxLibres(acteCode, praticienId, aPartirDu).stream().findFirst();
    }

    @Override
    public List<Creneau> creneauxLibres(String acteCode, String praticienId, LocalDate aPartirDu) {
        return appeler(() -> client.creneaux(acteCode, praticienId, aPartirDu.toString(), JOURS_DE_RECHERCHE)).stream()
                .sorted(Comparator.comparing(Creneau::debut))
                .toList();
    }

    @Override
    public void deplacer(Long rendezVousId, LocalDateTime nouveauDebut, Long fauteuilId) {
        try {
            appeler(() -> {
                client.deplacer(rendezVousId, new AgendaClient.Deplacement(nouveauDebut, fauteuilId));
                return true;
            });
        } catch (FeignException.FeignClientException refus) {
            throw new IllegalStateException("L'agenda a refusé le déplacement (créneau déjà pris, ou rendez-vous "
                    + "déjà annulé ou déplacé) : la proposition reste en attente.");
        }
    }

    /** Une réponse 4xx est un refus de l'agenda, rendue telle quelle ; tout le reste est une panne. */
    private <T> T appeler(Supplier<T> appel) {
        return disjoncteur.run(appel, erreur -> {
            if (erreur instanceof FeignException.FeignClientException refus) {
                throw refus;
            }
            log.warn("Agenda injoignable : {}", erreur.toString());
            throw new AgendaIndisponibleException();
        });
    }
}
