package tn.esprit.dentalcare.odontogramme.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.odontogramme.domain.TypeActe;
import tn.esprit.dentalcare.odontogramme.dto.ActeRequest;
import tn.esprit.dentalcare.odontogramme.dto.ActeResponse;
import tn.esprit.dentalcare.odontogramme.service.ActeService;
import tn.esprit.dentalcare.odontogramme.service.BusinessRuleException;

/** RabbitTemplate est simulé : ce test n'envoie rien à un RabbitMQ qui tourne. */
@SpringBootTest
class ActeEventsTest {

    @Autowired
    private ActeService service;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void oublierLesDonneesDeDemo() {
        clearInvocations(rabbitTemplate);
    }

    private static ActeRequest acte(int dent, TypeActe type, Long etapePlanId) {
        return new ActeRequest("patient-evt", "praticien-moreau", dent, type, null, etapePlanId, null);
    }

    @Test
    void unActeEnregistreEstAnnonceAvecSonEtape() {
        ActeResponse cree = service.creer(acte(11, TypeActe.DETARTRAGE, 12L));

        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("dentalcare.actes.events"),
                eq("acte.realise"), message.capture());
        ActeEvent event = (ActeEvent) message.getValue();
        assertEquals(cree.id(), event.acteId());
        assertEquals("patient-evt", event.patientId());
        assertEquals("DETARTRAGE", event.typeActe());
        assertEquals(11, event.dent());
        assertEquals(12L, event.etapePlanId());
    }

    @Test
    void unActeRefuseNEstPasAnnonce() {
        service.creer(acte(12, TypeActe.EXTRACTION, null));
        clearInvocations(rabbitTemplate);

        assertThrows(BusinessRuleException.class, () -> service.creer(acte(12, TypeActe.SOIN_CARIE, null)));

        verify(rabbitTemplate, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    @Test
    void lActeEstEnregistreMemeSiRabbitMQEstArrete() {
        doThrow(new AmqpConnectException(new RuntimeException("arrêté")))
                .when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));

        assertNotNull(service.lire(service.creer(acte(13, TypeActe.DETARTRAGE, null)).id()));
    }

    @Test
    void lesActesRecentsSontListesDuPlusRecentAuPlusAncien() {
        Long premier = service.creer(acte(14, TypeActe.DETARTRAGE, null)).id();
        Long second = service.creer(acte(15, TypeActe.DETARTRAGE, null)).id();

        assertEquals(java.util.List.of(second, premier), service.recents().stream().limit(2).map(ActeResponse::id).toList());
    }
}
