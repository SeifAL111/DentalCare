package tn.esprit.dentalcare.coordination.client;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Utilisé par les tests, sans agenda. */
@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "false")
public class AgendaHorsLigne implements AgendaPort {

    @Override
    public Optional<RendezVous> rendezVousDeLEtape(String patientId, Long etapePlanId) {
        return Optional.empty();
    }

    @Override
    public Optional<RendezVous> prochainRendezVous(String patientId) {
        return Optional.empty();
    }

    @Override
    public Optional<Creneau> premierCreneau(String acteCode, String praticienId, LocalDate aPartirDu) {
        return Optional.empty();
    }

    @Override
    public List<Creneau> creneauxLibres(String acteCode, String praticienId, LocalDate aPartirDu) {
        return List.of();
    }

    @Override
    public void deplacer(Long rendezVousId, LocalDateTime nouveauDebut, Long fauteuilId) {
        throw new AgendaIndisponibleException();
    }
}
