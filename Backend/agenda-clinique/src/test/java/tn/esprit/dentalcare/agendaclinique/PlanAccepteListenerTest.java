package tn.esprit.dentalcare.agendaclinique;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ActeAPlanifierResponse;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ReservationRequest;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanAccepteListener;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent;
import tn.esprit.dentalcare.agendaclinique.repository.FauteuilRepository;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;
import tn.esprit.dentalcare.agendaclinique.service.RendezVousService;

/** Événement « plan.accepte » : les actes sont enregistrés une seule fois, puis retirés une fois réservés. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "agenda.offres.verification-ms=3600000"})
class PlanAccepteListenerTest {

    @Autowired
    private PlanAccepteListener listener;

    @Autowired
    private ActeAPlanifierService service;

    @Autowired
    private RendezVousService rendezVousService;

    @Autowired
    private FauteuilRepository fauteuilRepository;

    private List<String> actesDuPlan(Long planId) {
        return service.lister().stream().filter(a -> a.planId().equals(planId))
                .map(ActeAPlanifierResponse::acteCode).toList();
    }

    @Test
    void lesActesDuPlanAttendentUnRendezVous() {
        PlanEvent event = new PlanEvent("plan.accepte", 901L, "PAT-MQ", "ACCEPTE", null, null, null,
                List.of("DEVIT", "DETARTRAGE"), LocalDateTime.now());

        listener.onPlanAccepte(event);
        listener.onPlanAccepte(event); // même message livré deux fois
        assertEquals(List.of("DEVIT", "DETARTRAGE"), actesDuPlan(901L));

        LocalDateTime debut = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(30).atTime(9, 0);
        Long fauteuil = fauteuilRepository.findByNumero("F3").orElseThrow().getId();
        rendezVousService.reserver(new ReservationRequest("PAT-MQ", "PRAT-001", fauteuil, "DEVIT", debut, null, null));
        assertEquals(List.of("DETARTRAGE"), actesDuPlan(901L));
    }
}
