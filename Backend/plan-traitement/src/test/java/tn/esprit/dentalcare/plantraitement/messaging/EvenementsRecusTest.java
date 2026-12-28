package tn.esprit.dentalcare.plantraitement.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.plantraitement.domain.EtapePlan;
import tn.esprit.dentalcare.plantraitement.domain.StatutEtape;
import tn.esprit.dentalcare.plantraitement.domain.StatutPlan;
import tn.esprit.dentalcare.plantraitement.dto.CreatePlanRequest;
import tn.esprit.dentalcare.plantraitement.dto.EtapeRequest;
import tn.esprit.dentalcare.plantraitement.dto.PlanResponse;
import tn.esprit.dentalcare.plantraitement.repository.EtapePlanRepository;
import tn.esprit.dentalcare.plantraitement.service.PlanTraitementService;
import tn.esprit.dentalcare.plantraitement.web.ApiException;

/** Événements reçus de l'odontogramme, du laboratoire et du suivi. RabbitTemplate est simulé. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false"})
class EvenementsRecusTest {

    private static final String PATIENT = "patient-test";

    @Autowired
    private PlanTraitementService service;

    @Autowired
    private EvenementsListener listener;

    @Autowired
    private EtapePlanRepository etapes;

    @Autowired
    private List<Binding> bindings;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private PlanResponse accepte(EtapeRequest... demandes) {
        PlanResponse plan = service.create(new CreatePlanRequest(PATIENT, List.of(demandes)));
        service.proposer(plan.id());
        return service.accepter(plan.id(), false, "dentiste");
    }

    private static EtapeRequest etape(int ordre, String acte, Integer dent) {
        return new EtapeRequest(ordre, acte, dent);
    }

    private PlanResponse relire(PlanResponse plan) {
        return service.getById(plan.id());
    }

    private static ActeEvent acte(Long etapeId, String patient, String type) {
        return new ActeEvent("acte.realise", 77L, patient, type, 36, etapeId, LocalDateTime.now());
    }

    private static LaboEvent refus(Long planId) {
        return new LaboEvent("prothese.commande.refusee", planId, "Aucun laboratoire n'accepte de commande");
    }

    private static SuiviEvent cicatrise(Long etapeId) {
        return new SuiviEvent("suivi.cicatrisation.confirmee", etapeId);
    }

    // ------------------------------------------------------------------ acte.realise

    @Test
    void unActeDeLOdontogrammeRealiseEtFactureLEtapeUneSeuleFois() {
        PlanResponse plan = accepte(etape(1, "DEVIT", 36), etape(2, "DETARTRAGE", null));
        Long devit = plan.etapes().get(0).id();

        listener.onActeRealise(acte(devit, PATIENT, "DEVITALISATION"));
        listener.onActeRealise(acte(devit, PATIENT, "DEVITALISATION"));

        assertEquals(StatutEtape.REALISEE, relire(plan).etapes().get(0).statut());
        assertEquals(1, service.getFactures(plan.id()).size());
        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(any(String.class), eq("plan.etape.realisee"), message.capture());
        assertEquals(77L, ((PlanEvent) message.getValue()).acteId());
    }

    @Test
    void unActeQuiNeCorrespondPasEstIgnore() {
        PlanResponse plan = accepte(etape(1, "DEVIT", 36), etape(2, "DETARTRAGE", null));
        Long devit = plan.etapes().get(0).id();
        Long detartrage = plan.etapes().get(1).id();

        listener.onActeRealise(acte(devit, "patient-autre", "DEVITALISATION")); // autre patient
        listener.onActeRealise(acte(devit, PATIENT, "EXTRACTION")); // autre acte
        listener.onActeRealise(acte(detartrage, PATIENT, "DETARTRAGE")); // pas dans l'ordre
        listener.onActeRealise(acte(null, PATIENT, "DEVITALISATION")); // acte hors plan
        listener.onActeRealise(acte(999999L, PATIENT, "DEVITALISATION")); // étape inconnue

        assertTrue(relire(plan).etapes().stream().noneMatch(e -> e.statut() == StatutEtape.REALISEE));
        assertEquals(0, service.getFactures(plan.id()).size());
    }

    // ------------------------------------------------------------------ Saga

    @Test
    void refusDuLaboratoire_lePlanRevientAPropose_puisPeutEtreAccepteDeNouveau() {
        PlanResponse plan = accepte(etape(1, "POSE_COURONNE", 36));

        listener.onLaboEvent(refus(plan.id()));
        listener.onLaboEvent(refus(plan.id())); // livré deux fois

        PlanResponse annule = relire(plan);
        assertEquals(StatutPlan.PROPOSE, annule.statut());
        assertNull(annule.devis().accepteLe());
        assertTrue(annule.motifRefusLabo().contains("Aucun laboratoire"));
        verify(rabbitTemplate).convertAndSend(any(String.class), eq("plan.acceptation.annulee"), any(Object.class));

        PlanResponse accepteDeNouveau = service.accepter(plan.id(), false, "dentiste");
        assertEquals(StatutPlan.ACCEPTE, accepteDeNouveau.statut());
        assertNull(accepteDeNouveau.motifRefusLabo());
        assertNotNull(accepteDeNouveau.devis().accepteLe());
    }

    @Test
    void refusDeLAgenda_lAcceptationEstAnnulee_etLeLaboratoireEstPrevenu() {
        PlanResponse plan = accepte(etape(1, "DEVIT", 36), etape(2, "DETARTRAGE", null));
        AgendaEvent refus = new AgendaEvent("agenda.reservation.refusee", plan.id(), "Aucun créneau libre pour DEVIT");
        listener.onAgendaEvent(refus);
        listener.onAgendaEvent(refus); // livré deux fois

        assertEquals(StatutPlan.PROPOSE, relire(plan).statut());
        assertTrue(relire(plan).motifRefusAgenda().contains("DEVIT"));
        verify(rabbitTemplate).convertAndSend(any(String.class), eq("plan.acceptation.annulee"), any(Object.class));
        assertNull(service.accepter(plan.id(), false, "dentiste").motifRefusAgenda());
    }

    @Test
    void refusDuLaboratoire_unPlanEnCoursNEstPasAnnule() {
        PlanResponse plan = accepte(etape(1, "EMPREINTE", 36), etape(2, "POSE_COURONNE", 36));
        service.realiserEtape(plan.id(), plan.etapes().get(0).id());

        listener.onLaboEvent(refus(plan.id()));

        assertEquals(StatutPlan.EN_COURS, relire(plan).statut());
        assertNotNull(relire(plan).motifRefusLabo());
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), eq("plan.acceptation.annulee"), any(Object.class));
    }

    @Test
    void lePlanAccepteDonneLaDentDeChaqueEtapeAuLaboratoire() {
        accepte(etape(1, "POSE_COURONNE", 36));

        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, atLeastOnce()).convertAndSend(any(String.class), eq("plan.accepte"), message.capture());
        assertEquals(36, ((PlanEvent) message.getValue()).etapesPlanifiees().get(0).dent());
    }

    // ------------------------------------------------------------------ cicatrisation

    private PlanResponse devitFaite(Integer dentSuivante) {
        PlanResponse plan = accepte(etape(1, "DEVIT", 36), etape(2, "EMPREINTE", dentSuivante));
        service.realiserEtape(plan.id(), plan.etapes().get(0).id());
        return relire(plan);
    }

    @Test
    void lEtapeSuivanteSurLaMemeDentAttendLaCicatrisation() {
        PlanResponse plan = devitFaite(36);
        Long empreinte = plan.etapes().get(1).id();
        assertEquals(StatutEtape.EN_ATTENTE_CICATRISATION, plan.etapes().get(1).statut());

        ApiException refus = assertThrows(ApiException.class, () -> service.realiserEtape(plan.id(), empreinte));
        assertTrue(refus.getMessage().contains("cicatrisation"));

        listener.onSuiviEvent(cicatrise(plan.etapes().get(0).id()));
        listener.onSuiviEvent(cicatrise(plan.etapes().get(0).id()));

        assertEquals(StatutEtape.PLANIFIEE, relire(plan).etapes().get(1).statut());
        service.realiserEtape(plan.id(), empreinte);
    }

    @Test
    void uneAutreDentOuUneEtapeSansDentNAttendPas() {
        assertEquals(StatutEtape.PLANIFIEE, devitFaite(26).etapes().get(1).statut());
        assertEquals(StatutEtape.PLANIFIEE, devitFaite(null).etapes().get(1).statut());
    }

    @Test
    void lEtapeSeDebloqueALaMain() {
        PlanResponse plan = devitFaite(36);
        Long empreinte = plan.etapes().get(1).id();

        assertEquals(StatutEtape.PLANIFIEE, service.debloquer(plan.id(), empreinte).statut());
        assertThrows(ApiException.class, () -> service.debloquer(plan.id(), empreinte));
    }

    @Test
    void lEtapeSeDebloqueQuandLeDelaiEstPasse() {
        PlanResponse plan = devitFaite(36);
        EtapePlan empreinte = etapes.findById(plan.etapes().get(1).id()).orElseThrow();
        assertEquals(LocalDate.now().plusDays(14), empreinte.getBloqueeJusquau());
        empreinte.setBloqueeJusquau(LocalDate.now());
        etapes.save(empreinte);

        assertEquals(StatutEtape.PLANIFIEE, relire(plan).etapes().get(1).statut());
        service.realiserEtape(plan.id(), empreinte.getId());
    }

    @Test
    void unEvenementSansEtapeEstIgnore() {
        listener.onSuiviEvent(cicatrise(null));
        listener.onSuiviEvent(cicatrise(999999L));
        listener.onLaboEvent(refus(999999L));
    }

    @Test
    void uneQueueParProducteur() {
        Map<String, String> queues = bindings.stream()
                .collect(Collectors.toMap(Binding::getDestination, b -> b.getExchange() + " " + b.getRoutingKey()));
        assertEquals(Map.of(
                "plan.agenda", "dentalcare.agenda.events agenda.reservation.refusee",
                "plan.actes", "dentalcare.actes.events acte.realise",
                "plan.labo", "dentalcare.labo.events prothese.commande.refusee",
                "plan.suivi", "dentalcare.suivi.events suivi.cicatrisation.confirmee"), queues);
    }
}
