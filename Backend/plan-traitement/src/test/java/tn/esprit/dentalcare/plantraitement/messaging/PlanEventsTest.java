package tn.esprit.dentalcare.plantraitement.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.plantraitement.dto.CreatePlanRequest;
import tn.esprit.dentalcare.plantraitement.dto.EtapeRequest;
import tn.esprit.dentalcare.plantraitement.dto.EtapeResponse;
import tn.esprit.dentalcare.plantraitement.dto.PlanResponse;
import tn.esprit.dentalcare.plantraitement.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.plantraitement.service.PlanTraitementService;

/** RabbitTemplate est simulé : ce test n'envoie rien à un RabbitMQ qui tourne. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false"})
class PlanEventsTest {

    @Autowired
    private PlanTraitementService service;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private PlanEvent envoye(String routingKey) {
        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(any(String.class), eq(routingKey), message.capture());
        return (PlanEvent) message.getValue();
    }

    private PlanResponse planAccepte() {
        PlanResponse plan = service.create(new CreatePlanRequest("PAT-EVT", List.of(
                new EtapeRequest(1, "DETARTRAGE", null), new EtapeRequest(2, "DETARTRAGE", null))));
        service.proposer(plan.id());
        return service.accepter(plan.id(), false, "dentiste");
    }

    @Test
    void planAccepteDonneLesEtapesEtGardeLesCodes() {
        List<Long> etapes = planAccepte().etapes().stream().map(EtapeResponse::id).toList();

        PlanEvent event = envoye("plan.accepte");

        assertEquals(List.of("DETARTRAGE", "DETARTRAGE"), event.actesPlanifies());
        assertEquals(etapes, event.etapesPlanifiees().stream().map(EtapePlanifiee::etapeId).toList());
        assertEquals(event.actesPlanifies(), event.etapesPlanifiees().stream().map(EtapePlanifiee::acteCode).toList());
    }

    @Test
    void laReservationDesSeancesEstDemandee_avecLesDelaisDuCatalogue() {
        PlanResponse plan = service.create(new CreatePlanRequest("PAT-EVT", List.of(
                new EtapeRequest(1, "EXTRACTION", 36), new EtapeRequest(2, "DETARTRAGE", null))));
        service.proposer(plan.id());
        service.accepter(plan.id(), true, "dentiste");

        PlanEvent event = envoye("plan.accepte");

        assertEquals(true, event.reserverSeances());
        assertEquals(List.of(7, 0), event.etapesPlanifiees().stream().map(EtapePlanifiee::delaiJours).toList());
    }

    @Test
    void planAbandonneEstAnnonce() {
        PlanResponse plan = planAccepte();
        service.abandonner(plan.id());

        PlanEvent event = envoye("plan.abandonne");

        assertEquals(plan.id(), event.planId());
        assertEquals("ABANDONNE", event.statutPlan());
    }
}
