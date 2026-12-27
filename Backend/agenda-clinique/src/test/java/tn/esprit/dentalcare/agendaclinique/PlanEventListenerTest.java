package tn.esprit.dentalcare.agendaclinique;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ActeAPlanifierResponse;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ReservationRequest;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEventListener;
import tn.esprit.dentalcare.agendaclinique.repository.FauteuilRepository;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;
import tn.esprit.dentalcare.agendaclinique.service.RendezVousService;

/** Événements de plan-traitement : un acte n'est proposé à la réservation que s'il reste à faire. */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "agenda.offres.verification-ms=3600000",
        // Le test appelle le listener lui-même : il ne doit pas prendre les messages d'un RabbitMQ qui tourne
        "spring.rabbitmq.listener.simple.auto-startup=false"})
class PlanEventListenerTest {

    @Autowired
    private PlanEventListener listener;

    @Autowired
    private ActeAPlanifierService service;

    @Autowired
    private RendezVousService rendezVousService;

    @Autowired
    private FauteuilRepository fauteuilRepository;

    @Autowired
    private List<Binding> bindings;

    private List<String> actesDuPlan(Long planId) {
        return service.lister().stream().filter(a -> a.planId().equals(planId))
                .map(ActeAPlanifierResponse::acteCode).toList();
    }

    private List<Long> etapesDuPlan(Long planId) {
        return service.lister().stream().filter(a -> a.planId().equals(planId))
                .map(ActeAPlanifierResponse::etapeId).toList();
    }

    private static PlanEvent accepte(Long planId, EtapePlanifiee... etapes) {
        return new PlanEvent("plan.accepte", planId, "PAT-" + planId, "ACCEPTE", null, null, null,
                List.of(etapes).stream().map(EtapePlanifiee::acteCode).toList(), LocalDateTime.now(), List.of(etapes), null);
    }

    /** Message au format d'avant : les codes des actes, sans les étapes. */
    private static PlanEvent accepteSansEtapes(Long planId, String... actes) {
        return new PlanEvent("plan.accepte", planId, "PAT-" + planId, "ACCEPTE", null, null, null,
                List.of(actes), LocalDateTime.now(), null, null);
    }

    private static PlanEvent realisee(Long planId, Long etapeId, String acteCode) {
        return new PlanEvent("plan.etape.realisee", planId, "PAT-" + planId, "EN_COURS", etapeId, acteCode, null,
                null, LocalDateTime.now(), null, null);
    }

    private static PlanEvent abandonne(Long planId) {
        return new PlanEvent("plan.abandonne", planId, "PAT-" + planId, "ABANDONNE", null, null, null,
                null, LocalDateTime.now(), null, null);
    }

    private void reserver(String patientId, String acteCode, int heure, Long etapeId) {
        LocalDateTime debut = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(30).atTime(heure, 0);
        Long fauteuil = fauteuilRepository.findByNumero("F3").orElseThrow().getId();
        rendezVousService.reserver(new ReservationRequest(patientId, "PRAT-001", fauteuil, acteCode, debut, etapeId, null));
    }

    @Test
    void lesActesDuPlanAttendentUnRendezVous() {
        PlanEvent event = accepteSansEtapes(901L, "DEVIT", "DETARTRAGE");

        listener.onPlanEvent(event);
        listener.onPlanEvent(event); // même message livré deux fois
        assertEquals(List.of("DEVIT", "DETARTRAGE"), actesDuPlan(901L));

        reserver("PAT-901", "DEVIT", 9, null);
        assertEquals(List.of("DETARTRAGE"), actesDuPlan(901L));
    }

    @Test
    void uneEtapeRealiseeQuitteLaListe() {
        listener.onPlanEvent(accepte(902L, new EtapePlanifiee(21L, "DEVIT"), new EtapePlanifiee(22L, "DETARTRAGE")));

        listener.onPlanEvent(realisee(902L, 21L, "DEVIT"));

        assertEquals(List.of(22L), etapesDuPlan(902L));
    }

    @Test
    void unPlanAbandonneQuitteLaListeEtNeRevientPas() {
        PlanEvent accepte = accepte(903L, new EtapePlanifiee(31L, "DEVIT"), new EtapePlanifiee(32L, "DETARTRAGE"));
        listener.onPlanEvent(accepte);

        listener.onPlanEvent(abandonne(903L));
        listener.onPlanEvent(abandonne(903L));
        listener.onPlanEvent(accepte); // livré une deuxième fois, après l'abandon

        assertEquals(List.of(), actesDuPlan(903L));
    }

    @Test
    void deuxFoisLeMemeActe_seuleLEtapeRealiseeQuitteLaListe() {
        listener.onPlanEvent(accepte(904L, new EtapePlanifiee(41L, "DETARTRAGE"), new EtapePlanifiee(42L, "DETARTRAGE")));

        listener.onPlanEvent(realisee(904L, 42L, "DETARTRAGE"));
        listener.onPlanEvent(realisee(904L, 42L, "DETARTRAGE"));

        assertEquals(List.of(41L), etapesDuPlan(904L));
    }

    @Test
    void deuxFoisLeMemeActe_unRendezVousNeRetireQueSonEtape() {
        listener.onPlanEvent(accepte(905L, new EtapePlanifiee(51L, "DETARTRAGE"), new EtapePlanifiee(52L, "DETARTRAGE")));

        reserver("PAT-905", "DETARTRAGE", 11, 51L);

        assertEquals(List.of(52L), etapesDuPlan(905L));
    }

    @Test
    void ancienneLigneSansEtape_unSeulActeEstRetireMemeSiLeMessageArriveDeuxFois() {
        listener.onPlanEvent(accepteSansEtapes(906L, "DETARTRAGE", "DETARTRAGE"));

        listener.onPlanEvent(realisee(906L, 61L, "DETARTRAGE"));
        listener.onPlanEvent(realisee(906L, 61L, "DETARTRAGE"));

        assertEquals(List.of("DETARTRAGE"), actesDuPlan(906L));
    }

    /** Une seule queue garde l'ordre d'envoi : « étape réalisée » ne peut pas passer avant « plan accepté ». */
    @Test
    void uneSeuleQueuePourLesEvenementsDuPlan() {
        assertEquals(Set.of("plan.accepte", "plan.etape.realisee", "plan.abandonne", "plan.acceptation.annulee"),
                bindings.stream().filter(b -> b.getDestination().equals("agenda.plans"))
                        .map(Binding::getRoutingKey).collect(Collectors.toSet()));
        assertEquals(Set.of("agenda.plans", "agenda.labo", "agenda.suivi"),
                bindings.stream().map(Binding::getDestination).collect(Collectors.toSet()));
    }
}
