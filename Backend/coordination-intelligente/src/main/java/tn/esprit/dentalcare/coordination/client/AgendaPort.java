package tn.esprit.dentalcare.coordination.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Ce que la coordination demande à l'agenda. Si l'agenda ne répond pas, chaque méthode lance
 * {@link AgendaIndisponibleException}.
 */
public interface AgendaPort {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RendezVous(Long id, String acteCode, LocalDateTime debut, String praticienId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Creneau(LocalDateTime debut, Long fauteuilId) {
    }

    /** Le prochain rendez-vous confirmé du patient pour cette étape de son plan. */
    Optional<RendezVous> rendezVousDeLEtape(String patientId, Long etapePlanId);

    /** Le prochain rendez-vous confirmé du patient, pour n'importe quel acte. */
    Optional<RendezVous> prochainRendezVous(String patientId);

    /** Le premier créneau libre à partir de cette date, avec le même praticien. */
    Optional<Creneau> premierCreneau(String acteCode, String praticienId, LocalDate aPartirDu);

    /** Tous les créneaux libres à partir de cette date, avec le même praticien, du plus proche au plus lointain. */
    List<Creneau> creneauxLibres(String acteCode, String praticienId, LocalDate aPartirDu);

    /** Déplace le rendez-vous, ou lance IllegalStateException si l'agenda refuse (créneau déjà pris...). */
    void deplacer(Long rendezVousId, LocalDateTime nouveauDebut, Long fauteuilId);
}
