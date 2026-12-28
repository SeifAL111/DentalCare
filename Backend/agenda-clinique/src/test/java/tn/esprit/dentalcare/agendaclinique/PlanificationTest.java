package tn.esprit.dentalcare.agendaclinique;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ReservationRequest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.RendezVousResponse;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEventListener;
import tn.esprit.dentalcare.agendaclinique.messaging.ReservationRefusee;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;
import tn.esprit.dentalcare.agendaclinique.service.FauteuilService;
import tn.esprit.dentalcare.agendaclinique.service.RendezVousService;

/** Plan accepté avec réservation automatique : ordre, délais, fauteuil, durée, et refus si c'est impossible. */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "agenda.offres.verification-ms=3600000",
        "spring.datasource.url=jdbc:h2:mem:planification;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.rabbitmq.listener.simple.auto-startup=false"})
@DirtiesContext
class PlanificationTest {

    @Autowired
    private PlanEventListener listener;
    @Autowired
    private RendezVousService rendezVous;
    @Autowired
    private ActeAPlanifierService actes;
    @Autowired
    private FauteuilService fauteuils;
    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private static PlanEvent accepte(Long planId, Boolean reserver, EtapePlanifiee... etapes) {
        return new PlanEvent("plan.accepte", planId, "AUTO-" + planId, "ACCEPTE", null, null, null, null,
                LocalDateTime.now(), List.of(etapes), reserver);
    }

    private List<RendezVousResponse> seances(Long planId) {
        return rendezVous.lister("AUTO-" + planId, null, null);
    }

    private long enAttente(Long planId) {
        return actes.lister().stream().filter(a -> a.planId().equals(planId)).count();
    }

    @Test
    void lesSeancesSuiventLOrdreEtLesDelais() {
        PlanEvent event = accepte(1L, true, new EtapePlanifiee(11L, "DETARTRAGE", null, 0),
                new EtapePlanifiee(12L, "DEVIT", 36, 14), new EtapePlanifiee(13L, "EMPREINTE", 36, 7),
                new EtapePlanifiee(14L, "POSE_COURONNE", 36, 0));
        listener.onPlanEvent(event);
        listener.onPlanEvent(event); // livré deux fois

        List<RendezVousResponse> s = seances(1L); // triées par date
        assertEquals(List.of("DETARTRAGE", "DEVIT", "EMPREINTE", "POSE_COURONNE"), s.stream().map(RendezVousResponse::acteCode).toList());
        assertEquals(List.of(11L, 12L, 13L, 14L), s.stream().map(RendezVousResponse::etapePlanId).toList());
        assertTrue(s.get(0).debut().toLocalDate().isAfter(LocalDate.now()));
        assertTrue(s.get(1).debut().toLocalDate().isAfter(s.get(0).debut().toLocalDate()), "une séance par jour");
        assertFalse(s.get(2).debut().toLocalDate().isBefore(s.get(1).debut().toLocalDate().plusDays(14)), "cicatrisation");
        assertFalse(s.get(3).debut().toLocalDate().isBefore(s.get(2).debut().toLocalDate().plusDays(7)));
        assertEquals(1, s.stream().map(RendezVousResponse::praticienId).distinct().count(), "le même praticien");
        assertEquals(60, s.get(1).dureeMinutes());
        assertEquals(0, enAttente(1L));
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), eq("agenda.reservation.refusee"), any(Object.class));
    }

    @Test
    void uneAutreDentNAttendPasLaCicatrisation_etLaPoseAttendLeLaboratoire() {
        listener.onPlanEvent(accepte(2L, true, new EtapePlanifiee(21L, "EXTRACTION", 18, 7),
                new EtapePlanifiee(22L, "DETARTRAGE", null, 0), new EtapePlanifiee(23L, "POSE_COURONNE", 46, 0)));

        List<RendezVousResponse> s = seances(2L);
        assertTrue(s.get(1).debut().toLocalDate().isBefore(s.get(0).debut().toLocalDate().plusDays(7)));
        assertFalse(s.get(2).debut().toLocalDate().isBefore(LocalDate.now().plusDays(14)), "la couronne est promise dans 14 jours");
    }

    @Test
    void sansDemande_laReservationResteManuelle() {
        listener.onPlanEvent(accepte(3L, null, new EtapePlanifiee(31L, "DETARTRAGE", null, 0)));
        assertEquals(List.of(), seances(3L));
        assertEquals(1, enAttente(3L));
    }

    @Test
    void uneSeanceDejaPriseALaMainEstGardee() {
        PlanEvent manuel = accepte(4L, false, new EtapePlanifiee(41L, "DETARTRAGE", null, 0), new EtapePlanifiee(42L, "DETARTRAGE", null, 0));
        listener.onPlanEvent(manuel);
        LocalDateTime debut = LocalDate.now().plusDays(3).with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY)).atTime(17, 0);
        rendezVous.reserver(new ReservationRequest("AUTO-4", "PRAT-001", fauteuils.lister().get(0).id(), "DETARTRAGE", debut, 41L, null));

        listener.onPlanEvent(accepte(4L, true, manuel.etapesPlanifiees().toArray(EtapePlanifiee[]::new)));

        List<RendezVousResponse> s = seances(4L);
        assertEquals(List.of(41L, 42L), s.stream().map(RendezVousResponse::etapePlanId).toList());
        assertEquals(debut, s.get(0).debut());
    }

    /** La première séance trouve un créneau, la deuxième a un acte inconnu : rien ne reste réservé. */
    @Test
    void siUneSeanceEstImpossible_rienNEstReserve_etLePlanEstPrevenu() {
        listener.onPlanEvent(accepte(5L, true, new EtapePlanifiee(51L, "DETARTRAGE", null, 0), new EtapePlanifiee(52L, "INCONNU", null, 0)));

        assertEquals(List.of(), seances(5L));
        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("dentalcare.agenda.events"), eq("agenda.reservation.refusee"), message.capture());
        ReservationRefusee refus = (ReservationRefusee) message.getValue();
        assertEquals(5L, refus.planId());
        assertTrue(refus.motif().contains("INCONNU"), refus.motif());
    }

    @Test
    void sansFauteuil_laReservationEstRefusee() {
        fauteuils.lister().forEach(f -> fauteuils.changerEtat(f.id(), false));
        try {
            listener.onPlanEvent(accepte(6L, true, new EtapePlanifiee(61L, "DETARTRAGE", null, 0)));
        } finally {
            fauteuils.lister().forEach(f -> fauteuils.changerEtat(f.id(), true));
        }
        assertEquals(List.of(), seances(6L));
        verify(rabbitTemplate).convertAndSend(eq("dentalcare.agenda.events"), eq("agenda.reservation.refusee"), any(Object.class));
    }
}
