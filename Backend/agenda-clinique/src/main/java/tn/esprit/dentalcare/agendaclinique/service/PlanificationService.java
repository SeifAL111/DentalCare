package tn.esprit.dentalcare.agendaclinique.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.agendaclinique.domain.RendezVous;
import tn.esprit.dentalcare.agendaclinique.domain.StatutRdv;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.CreneauResponse;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.agendaclinique.repository.RendezVousRepository;
import tn.esprit.dentalcare.agendaclinique.web.ApiException;

/**
 * Réserve toutes les séances d'un plan accepté : dans l'ordre des étapes, une séance par jour, avec le même
 * praticien. Une dent qui cicatrise attend le délai du catalogue ; une couronne attend le laboratoire.
 */
@Service
public class PlanificationService {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CreneauService creneaux;
    private final ReservationEngine reservation;
    private final RendezVousRepository rendezVous;
    private final int delaiProthese;

    public PlanificationService(CreneauService creneaux, ReservationEngine reservation, RendezVousRepository rendezVous,
            @Value("${agenda.planification.delai-prothese-jours:14}") int delaiProthese) {
        this.creneaux = creneaux;
        this.reservation = reservation;
        this.rendezVous = rendezVous;
        this.delaiProthese = delaiProthese;
    }

    /**
     * Tout ou rien : si une séance est impossible, l'exception annule la transaction, donc les séances déjà
     * réservées pour ce plan. Une étape qui a déjà son rendez-vous le garde. Renvoie le nombre de séances réservées.
     */
    @Transactional
    public int reserverSeances(Long planId, String patientId, List<EtapePlanifiee> etapes) {
        LocalDate auPlusTot = LocalDate.now().plusDays(1);
        Map<Integer, LocalDate> dentPrete = new HashMap<>(); // fin de cicatrisation de chaque dent
        String praticien = null;
        int reservees = 0;
        for (EtapePlanifiee etape : etapes) {
            Optional<RendezVous> dejaPris = rendezVous.findByEtapePlanIdInAndStatut(List.of(etape.etapeId()), StatutRdv.CONFIRME)
                    .stream().findFirst();
            RendezVous seance;
            if (dejaPris.isPresent()) {
                seance = dejaPris.get();
            } else {
                LocalDate date = plusTard(auPlusTot, dentPrete.get(etape.dent()));
                if ("POSE_COURONNE".equals(etape.acteCode())) {
                    date = plusTard(date, LocalDate.now().plusDays(delaiProthese));
                }
                seance = reserver(planId, patientId, etape, praticien, date);
                reservees++;
            }
            praticien = seance.getPraticienId();
            LocalDate jour = seance.getDebut().toLocalDate();
            auPlusTot = plusTard(auPlusTot, jour.plusDays(1));
            if (etape.dent() != null && etape.delaiJours() != null) {
                dentPrete.merge(etape.dent(), jour.plusDays(etape.delaiJours()), PlanificationService::plusTard);
            }
        }
        return reservees;
    }

    /** Le premier créneau libre. S'il est pris entre-temps, ou si le patient est occupé (409), le suivant. */
    private RendezVous reserver(Long planId, String patientId, EtapePlanifiee etape, String praticien, LocalDate date) {
        List<CreneauResponse> libres = creneaux.rechercher(etape.acteCode(), praticien, date, CreneauService.MAX_JOURS).stream()
                .sorted(Comparator.comparing(CreneauResponse::debut)).toList();
        for (CreneauResponse c : libres) {
            try {
                return reservation.reserver(new DemandeReservation(patientId, c.praticienId(), c.fauteuilId(), etape.acteCode(),
                        c.debut(), false, etape.etapeId(), "Plan n° " + planId));
            } catch (ApiException e) {
                if (e.getStatus() != HttpStatus.CONFLICT) {
                    throw e;
                }
            }
        }
        throw new ApiException(HttpStatus.CONFLICT, "Aucun créneau libre pour " + etape.acteCode() + " à partir du " + date.format(JOUR));
    }

    private static LocalDate plusTard(LocalDate a, LocalDate b) {
        return b != null && b.isAfter(a) ? b : a;
    }
}
