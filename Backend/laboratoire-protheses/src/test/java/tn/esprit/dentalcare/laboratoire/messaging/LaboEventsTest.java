package tn.esprit.dentalcare.laboratoire.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.domain.StatutProthese;
import tn.esprit.dentalcare.laboratoire.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.laboratoire.service.CommandeProtheseService;

/** Commandes créées par les plans, et événements publiés par le laboratoire. RabbitTemplate est simulé. */
@SpringBootTest
class LaboEventsTest {

    @Autowired
    private PlanEventListener listener;

    @Autowired
    private CommandeProtheseService service;

    @Autowired
    private RetardJob retardJob;

    @Autowired
    private List<Binding> bindings;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void tousLesLaboratoiresAcceptentDesCommandes() {
        service.listerLaboratoires().forEach(l -> service.reprendre(l.getId()));
    }

    private static PlanEvent plan(String type, Long planId, EtapePlanifiee... etapes) {
        return new PlanEvent(type, planId, "patient-test", List.of(etapes));
    }

    private static PlanEvent accepte(Long planId) {
        return plan("plan.accepte", planId,
                new EtapePlanifiee(planId * 10, "DEVIT", 36),
                new EtapePlanifiee(planId * 10 + 1, "POSE_COURONNE", 36));
    }

    private List<CommandeProthese> commandes(Long planId) {
        return service.listerCommandes().stream().filter(c -> planId.equals(c.getPlanId())).toList();
    }

    private void suspendreTous() {
        service.listerLaboratoires().forEach(l -> service.suspendre(l.getId()));
    }

    private LaboEvent publie(String cle) {
        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("dentalcare.labo.events"), eq(cle), message.capture());
        return (LaboEvent) message.getValue();
    }

    @Test
    void unPlanAccepteCreeUneCommandeParCouronneUneSeuleFois() {
        listener.onPlanEvent(accepte(501L));
        listener.onPlanEvent(accepte(501L));

        List<CommandeProthese> commandes = commandes(501L);
        assertEquals(1, commandes.size());
        CommandeProthese commande = commandes.get(0);
        assertEquals("patient-test", commande.getPatientId());
        assertEquals(5011L, commande.getEtapePlanId());
        assertEquals(36, commande.getDent());
        assertEquals(StatutProthese.EN_ATTENTE, commande.getStatut());
        assertTrue(commande.getDatePromesse().isAfter(LocalDate.now()));
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    @Test
    void sansCouronneIlNYARienACommander() {
        suspendreTous();
        listener.onPlanEvent(plan("plan.accepte", 502L, new EtapePlanifiee(5020L, "DEVIT", 36)));

        assertEquals(0, commandes(502L).size());
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    @Test
    void laboratoireSuspendu_laCommandeEstRefusee_puisAccepteeApresLaReprise() {
        suspendreTous();
        listener.onPlanEvent(accepte(503L));

        assertEquals(0, commandes(503L).size());
        LaboEvent refus = publie("prothese.commande.refusee");
        assertEquals(503L, refus.planId());
        assertFalse(refus.motif().isBlank());

        service.listerLaboratoires().forEach(l -> service.reprendre(l.getId()));
        listener.onPlanEvent(plan("plan.acceptation.annulee", 503L));
        listener.onPlanEvent(accepte(503L));
        assertEquals(1, commandes(503L).size());
    }

    @Test
    void unPlanAbandonneAnnuleLesCommandesPasEncoreEnFabrication() {
        listener.onPlanEvent(accepte(504L));
        listener.onPlanEvent(accepte(505L));
        Long enFabrication = commandes(505L).get(0).getId();
        service.changerStatut(enFabrication, StatutProthese.ACCEPTEE);
        service.changerStatut(enFabrication, StatutProthese.EN_FABRICATION);

        listener.onPlanEvent(plan("plan.abandonne", 504L));
        listener.onPlanEvent(plan("plan.abandonne", 505L));

        assertEquals(StatutProthese.ANNULEE, commandes(504L).get(0).getStatut());
        assertEquals(StatutProthese.EN_FABRICATION, commandes(505L).get(0).getStatut());
        assertThrows(IllegalStateException.class,
                () -> service.changerStatut(commandes(504L).get(0).getId(), StatutProthese.ACCEPTEE));
    }

    @Test
    void uneProthesePreteEstAnnoncee() {
        listener.onPlanEvent(accepte(506L));
        Long id = commandes(506L).get(0).getId();
        for (StatutProthese statut : List.of(StatutProthese.ACCEPTEE, StatutProthese.EN_FABRICATION,
                StatutProthese.CONTROLE, StatutProthese.PRETE)) {
            service.changerStatut(id, statut);
        }

        LaboEvent prete = publie("prothese.prete");
        assertEquals(id, prete.commandeId());
        assertEquals(5061L, prete.etapePlanId());
        assertEquals("patient-test", prete.patientId());
    }

    @Test
    void unRetardEstAnnonceUneSeuleFois_etRetenteSiRabbitMQEstArrete() {
        retardJob.verifierRetards(); // retards des données de démo
        clearInvocations(rabbitTemplate);
        Long labo = service.listerLaboratoires().get(0).getId();
        CommandeProthese enRetard = service.creerCommande(CommandeProthese.builder().patientId("patient-test")
                .typeProthese("Couronne").datePromesse(LocalDate.now().minusDays(1)).build(), labo);

        doThrow(new AmqpConnectException(new RuntimeException("arrêté")))
                .when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));
        assertEquals(0, retardJob.verifierRetards());

        doNothing().when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));
        assertEquals(1, retardJob.verifierRetards());
        assertEquals(0, retardJob.verifierRetards());

        ArgumentCaptor<Object> messages = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, times(2)).convertAndSend(eq("dentalcare.labo.events"), eq("prothese.en.retard"), messages.capture());
        LaboEvent retard = (LaboEvent) messages.getValue();
        assertEquals(enRetard.getId(), retard.commandeId());
        assertTrue(retard.nouvelleDate().isAfter(LocalDate.now()));
    }

    @Test
    void unLaboratoireSuspenduRefuseAussiUneCommandeDirecte() {
        suspendreTous();
        Long labo = service.listerLaboratoires().get(0).getId();
        assertThrows(IllegalStateException.class,
                () -> service.creerCommande(CommandeProthese.builder().patientId("patient-test").build(), labo));
    }

    @Test
    void uneSeuleQueuePourLesEvenementsDuPlan() {
        assertEquals(3, bindings.size());
        assertTrue(bindings.stream().allMatch(b -> b.getDestination().equals("labo.plans")));
    }
}
