package tn.esprit.dentalcare.suivi.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import tn.esprit.dentalcare.suivi.dto.ReponseRequest;
import tn.esprit.dentalcare.suivi.dto.SuiviRequest;
import tn.esprit.dentalcare.suivi.dto.SuiviResponse;
import tn.esprit.dentalcare.suivi.entity.Protocole;
import tn.esprit.dentalcare.suivi.entity.StatutSuivi;
import tn.esprit.dentalcare.suivi.entity.Suivi;
import tn.esprit.dentalcare.suivi.repository.ProtocoleRepository;
import tn.esprit.dentalcare.suivi.repository.QuestionSuiviRepository;
import tn.esprit.dentalcare.suivi.repository.SuiviRepository;
import tn.esprit.dentalcare.suivi.service.ReponseService;
import tn.esprit.dentalcare.suivi.service.SuiviService;

/** Ouverture des suivis par événement, et événements publiés par le suivi. RabbitTemplate est simulé. */
@SpringBootTest
class SuiviEventsTest {

    @Autowired
    private EtapeRealiseeListener etapes;

    @Autowired
    private ActeRealiseListener actes;

    @Autowired
    private SuiviService service;

    @Autowired
    private ReponseService reponses;

    @Autowired
    private SuiviRepository suivis;

    @Autowired
    private ProtocoleRepository protocoles;

    @Autowired
    private QuestionSuiviRepository questions;

    @Autowired
    private List<Binding> bindings;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private static PlanEvent etape(String patient, Long etapeId, Long acteId) {
        return new PlanEvent("plan.etape.realisee", 1L, patient, "EN_COURS", etapeId, "DEVIT", 36, null,
                LocalDateTime.now(), acteId);
    }

    private static ActeEvent acte(String patient, Long acteId, Long etapeId, String type) {
        return new ActeEvent("acte.realise", acteId, patient, type, etapeId);
    }

    private Protocole protocole() {
        return protocoles.findByActeCode("DEVITALISATION").orElseThrow();
    }

    private Long suiviOuvert(String patient, Long etapeId) {
        etapes.onEtapeRealisee(etape(patient, etapeId, null));
        return suivis.findByPatientId(patient).get(0).getId();
    }

    private SuiviEvent publie(String cle) {
        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("dentalcare.suivi.events"), eq(cle), message.capture());
        return (SuiviEvent) message.getValue();
    }

    // ------------------------------------------------------------------ un acte = un suivi

    @Test
    void unActeDUnPlanNOuvreQuUnSuivi_quelQueSoitLOrdre() {
        // Appel Feign de l'odontogramme, puis les deux événements
        service.openSuivi(new SuiviRequest("P-FEIGN", 900L, protocole().getId(), 90L));
        actes.onActeRealise(acte("P-FEIGN", 900L, 90L, "DEVITALISATION"));
        etapes.onEtapeRealisee(etape("P-FEIGN", 90L, 900L));
        assertEquals(1, suivis.findByPatientId("P-FEIGN").size());

        // Suivi arrêté pendant l'appel Feign : les événements arrivent dans un ordre quelconque
        etapes.onEtapeRealisee(etape("P-PANNE", 91L, 901L));
        actes.onActeRealise(acte("P-PANNE", 901L, 91L, "DEVITALISATION"));
        actes.onActeRealise(acte("P-PANNE", 901L, 91L, "DEVITALISATION"));
        List<Suivi> ouverts = suivis.findByPatientId("P-PANNE");
        assertEquals(1, ouverts.size());
        assertEquals(901L, ouverts.get(0).getActeId());
        assertEquals(91L, ouverts.get(0).getEtapePlanId());
    }

    @Test
    void uneEtapeMarqueeALaMainPuisLActe_unSeulSuivi() {
        etapes.onEtapeRealisee(etape("P-MAIN", 92L, null));
        assertNull(suivis.findByPatientId("P-MAIN").get(0).getActeId());

        service.openSuivi(new SuiviRequest("P-MAIN", 902L, protocole().getId(), 92L));
        actes.onActeRealise(acte("P-MAIN", 902L, 92L, "DEVITALISATION"));

        assertEquals(1, suivis.findByPatientId("P-MAIN").size());
        assertEquals(902L, suivis.findByPatientId("P-MAIN").get(0).getActeId());
    }

    @Test
    void unActeEtUneEtapeDeMemeNumeroSontDifferents() {
        etapes.onEtapeRealisee(etape("P-NUM", 93L, null));
        actes.onActeRealise(acte("P-NUM", 93L, null, "DEVITALISATION"));
        assertEquals(2, suivis.findByPatientId("P-NUM").size());
    }

    @Test
    void sansProtocoleAucunSuivi() {
        actes.onActeRealise(acte("P-SANS", 904L, null, "DETARTRAGE"));
        assertEquals(0, suivis.findByPatientId("P-SANS").size());
    }

    // ------------------------------------------------------------------ événements publiés

    @Test
    void uneReponseAuDessusDuSeuilAnnonceUneComplication() {
        Long id = suiviOuvert("P-DOULEUR", 94L);
        Long question = questions.findAll().get(0).getId();

        reponses.enregistrerReponse(id, new ReponseRequest(1, question, 3));
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));

        reponses.enregistrerReponse(id, new ReponseRequest(3, question, 8));
        SuiviEvent event = publie("suivi.complication.suspectee");
        assertEquals(id, event.suiviId());
        assertEquals("P-DOULEUR", event.patientId());
        assertEquals("Douleur 8 à J+3 (seuil 7)", event.motif());
    }

    @Test
    void sansReponseLePatientEstSignaleUneFois_etUneReponseReactiveLeSuivi() {
        Long id = suiviOuvert("P-SILENCE", 95L);
        LocalDate ouverture = LocalDate.now();

        assertEquals(0, service.verifierReponses(id, ouverture.plusDays(2)).size()); // J+1 dépassé d'un seul jour
        List<SuiviResponse> signales = service.verifierReponses(id, ouverture.plusDays(3));
        assertEquals(0, service.verifierReponses(id, ouverture.plusDays(3)).size());

        assertEquals(StatutSuivi.SANS_REPONSE, signales.get(0).getStatut());
        assertEquals(1, publie("suivi.patient.sans.reponse").jour());

        reponses.enregistrerReponse(id, new ReponseRequest(1, questions.findAll().get(0).getId(), 2));
        assertEquals(StatutSuivi.ACTIF, service.getSuiviById(id).getStatut());
        assertEquals(0, service.verifierReponses(id, ouverture.plusDays(3)).size());
    }

    @Test
    void leRappelPartLeJourDuControle_uneSeuleFois() {
        Long id = suiviOuvert("P-RAPPEL", 99L);
        LocalDate ouverture = LocalDate.now();

        assertEquals(0, service.envoyerRappels(id, ouverture).size()); // aucun contrôle le jour du soin
        assertEquals(1, service.envoyerRappels(id, ouverture.plusDays(1)).size());
        assertEquals(0, service.envoyerRappels(id, ouverture.plusDays(1)).size()); // le job passe chaque heure
        SuiviEvent event = publie("suivi.controle.prevu");
        assertEquals(1, event.jour());
        assertEquals("P-RAPPEL", event.patientId());
        assertEquals(StatutSuivi.ACTIF, service.getSuiviById(id).getStatut());
    }

    @Test
    void pasDeRappelSiLePatientADejaRepondu_niQuandLeControleEstDepasse() {
        Long id = suiviOuvert("P-REPONDU", 100L);
        LocalDate ouverture = LocalDate.now();
        Long question = questions.findAll().get(0).getId();
        reponses.enregistrerReponse(id, new ReponseRequest(1, question, 2));

        assertEquals(0, service.envoyerRappels(id, ouverture.plusDays(1)).size());
        assertEquals(0, service.envoyerRappels(id, ouverture.plusDays(5)).size()); // J+3 dépassé : sans réponse, pas un rappel
        assertEquals(1, service.envoyerRappels(id, ouverture.plusDays(3)).size());
        assertEquals(3, publie("suivi.controle.prevu").jour());
    }

    @Test
    void laClotureConfirmeLaCicatrisation() {
        Long id = suiviOuvert("P-GUERI", 96L);

        service.cloturer(id);

        assertEquals(96L, publie("suivi.cicatrisation.confirmee").etapePlanId());
    }

    @Test
    void uneQueueParProducteur() {
        Map<String, String> queues = bindings.stream()
                .collect(Collectors.toMap(Binding::getDestination, Binding::getRoutingKey));
        assertEquals(Map.of("suivi.etapes-realisees", "plan.etape.realisee", "suivi.actes", "acte.realise"), queues);
    }

    @Test
    void tousLesSuivisSontListesDuPlusRecentAuPlusAncien() {
        Long premier = suiviOuvert("P-LISTE-1", 97L);
        Long second = suiviOuvert("P-LISTE-2", 98L);

        assertEquals(List.of(second, premier), service.lister().stream().limit(2).map(SuiviResponse::getId).toList());
    }
}
