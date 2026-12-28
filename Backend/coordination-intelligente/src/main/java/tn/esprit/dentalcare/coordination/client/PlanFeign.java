package tn.esprit.dentalcare.coordination.client;

import feign.FeignException;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

/** Appels OpenFeign vers plan-traitement, avec le même disjoncteur et la même règle que pour l'agenda. */
@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class PlanFeign implements PlanPort {

    private static final Logger log = LoggerFactory.getLogger(PlanFeign.class);

    private final PlanClient client;
    private final CircuitBreaker disjoncteur;

    public PlanFeign(PlanClient client, CircuitBreakerFactory<?, ?> disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.create("plan-traitement");
    }

    @Override
    public Set<String> actesDuCatalogue() {
        return appeler(client::catalogue).stream().map(PlanClient.Acte::code).collect(Collectors.toSet());
    }

    @Override
    public Long creerBrouillon(String patientId, List<Etape> etapes) {
        List<PlanClient.EtapeACreer> lignes = IntStream.range(0, etapes.size())
                .mapToObj(i -> new PlanClient.EtapeACreer(i + 1, etapes.get(i).acteCode(), etapes.get(i).dent())).toList();
        try {
            return appeler(() -> client.creer(new PlanClient.PlanACreer(patientId, lignes))).id();
        } catch (FeignException.FeignClientException refus) {
            throw new IllegalStateException("Le plan a été refusé (acte impossible sur une dent absente, ou acte retiré du "
                    + "catalogue) : la proposition reste en attente.");
        }
    }

    private <T> T appeler(Supplier<T> appel) {
        return disjoncteur.run(appel, erreur -> {
            if (erreur instanceof FeignException.FeignClientException refus) {
                throw refus;
            }
            log.warn("plan-traitement injoignable : {}", erreur.toString());
            throw new PlanIndisponibleException();
        });
    }
}
