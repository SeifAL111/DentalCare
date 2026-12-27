package tn.esprit.dentalcare.agendaclinique;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.agendaclinique.domain.StatutRdv;
import tn.esprit.dentalcare.agendaclinique.dto.ListeAttenteDtos.InscriptionRequest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ActeAPlanifierResponse;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.RendezVousResponse;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ReservationRequest;
import tn.esprit.dentalcare.agendaclinique.messaging.AgendaEvent;
import tn.esprit.dentalcare.agendaclinique.messaging.LaboEvent;
import tn.esprit.dentalcare.agendaclinique.messaging.LaboEventListener;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEvent.EtapePlanifiee;
import tn.esprit.dentalcare.agendaclinique.messaging.PlanEventListener;
import tn.esprit.dentalcare.agendaclinique.messaging.SuiviEvent;
import tn.esprit.dentalcare.agendaclinique.messaging.SuiviEventListener;
import tn.esprit.dentalcare.agendaclinique.repository.FauteuilRepository;
import tn.esprit.dentalcare.agendaclinique.service.ActeAPlanifierService;
import tn.esprit.dentalcare.agendaclinique.service.CreneauService;
import tn.esprit.dentalcare.agendaclinique.service.ListeAttenteService;
import tn.esprit.dentalcare.agendaclinique.service.RendezVousService;

/** Saga annulée, prothèse prête, complication et créneau libéré. RabbitTemplate est simulé. */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "agenda.offres.verification-ms=3600000",
        "spring.rabbitmq.listener.simple.auto-startup=false"})
class EvenementsTest {

    @Autowired
    private PlanEventListener planListener;

    @Autowired
    private LaboEventListener laboListener;

    @Autowired
    private SuiviEventListener suiviListener;

    @Autowired
    private ActeAPlanifierService actes;

    @Autowired
    private RendezVousService rendezVous;

    @Autowired
    private CreneauService creneaux;

    @Autowired
    private ListeAttenteService listeAttente;

    @Autowired
    private FauteuilRepository fauteuils;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private static PlanEvent plan(String type, Long planId, EtapePlanifiee... etapes) {
        return new PlanEvent(type, planId, "PAT-" + planId, null, null, null, null, null, LocalDateTime.now(), List.of(etapes), null);
    }

    private List<ActeAPlanifierResponse> aPlanifier(Long planId) {
        return actes.lister().stream().filter(a -> a.planId().equals(planId)).toList();
    }

    private RendezVousResponse reserver(String patientId, String acteCode, int heure, Long etapeId) {
        LocalDateTime debut = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(40).atTime(heure, 0);
        Long fauteuil = fauteuils.findByNumero("F3").orElseThrow().getId();
        return rendezVous.reserver(new ReservationRequest(patientId, "PRAT-001", fauteuil, acteCode, debut, etapeId, null));
    }

    private AgendaEvent creneauLibere() {
        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("dentalcare.agenda.events"), eq("creneau.libere"), message.capture());
        return (AgendaEvent) message.getValue();
    }

    @Test
    void acceptationAnnulee_lesActesEtLesRendezVousSontRetires_puisReviennentSiLePlanEstAccepteDeNouveau() {
        PlanEvent accepte = plan("plan.accepte", 801L, new EtapePlanifiee(8011L, "DEVIT"), new EtapePlanifiee(8012L, "POSE_COURONNE"));
        planListener.onPlanEvent(accepte);
        RendezVousResponse pris = reserver("PAT-801", "DEVIT", 9, 8011L);
        RendezVousResponse autre = reserver("PAT-801", "DETARTRAGE", 11, null);

        planListener.onPlanEvent(plan("plan.acceptation.annulee", 801L));
        planListener.onPlanEvent(plan("plan.acceptation.annulee", 801L));

        assertEquals(0, aPlanifier(801L).size());
        assertEquals(StatutRdv.ANNULE, rendezVous.get(pris.id()).statut());
        assertEquals(StatutRdv.CONFIRME, rendezVous.get(autre.id()).statut());

        planListener.onPlanEvent(accepte);
        assertEquals(2, aPlanifier(801L).size());
    }

    @Test
    void uneProthesePreteMarqueLActeAPlanifier() {
        planListener.onPlanEvent(plan("plan.accepte", 802L, new EtapePlanifiee(8021L, "POSE_COURONNE")));
        assertNull(aPlanifier(802L).get(0).prothesePreteLe());

        laboListener.onLaboEvent(new LaboEvent("prothese.prete", 5L, 8021L, LocalDateTime.now()));
        laboListener.onLaboEvent(new LaboEvent("prothese.prete", 6L, null, LocalDateTime.now())); // commande hors plan

        assertNotNull(aPlanifier(802L).get(0).prothesePreteLe());
    }

    @Test
    void uneComplicationReserveUnSeulCreneauDUrgenceParSuivi() {
        SuiviEvent complication = new SuiviEvent("suivi.complication.suspectee", 44L, "PAT-803", "Douleur 8 à J+3 (seuil 7)");

        boolean unCreneauExiste = !creneaux.rechercher("URGENCE", null, LocalDate.now(), 3).isEmpty();
        suiviListener.onSuiviEvent(complication);
        suiviListener.onSuiviEvent(complication);

        List<RendezVousResponse> rdvs = rendezVous.lister("PAT-803", null, null);
        assertEquals(unCreneauExiste ? 1 : 0, rdvs.size());
        rdvs.forEach(r -> {
            assertTrue(r.urgence());
            assertEquals("Douleur 8 à J+3 (seuil 7)", r.motif());
        });
    }

    @Test
    void unCreneauLibereEstAnnonceAvecLePatientQuiRecoitLOffre() {
        listeAttente.inscrire(new InscriptionRequest("PAT-ATTENTE", "DETARTRAGE", "PRAT-001"));
        RendezVousResponse rdv = reserver("PAT-804", "DEVIT", 14, null);

        rendezVous.annuler(rdv.id());

        AgendaEvent event = creneauLibere();
        assertEquals(rdv.id(), event.rendezVousId());
        assertEquals("PAT-ATTENTE", event.patientOffre());
        assertNotNull(event.offreExpireLe());
        listeAttente.listerEnAttente().forEach(i -> listeAttente.desinscrire(i.id()));
    }

    @Test
    void sansPatientEnAttenteLeCreneauEstAnnonceSansOffre() {
        RendezVousResponse rdv = reserver("PAT-805", "DEVIT", 15, null);

        rendezVous.annuler(rdv.id());

        assertNull(creneauLibere().patientOffre());
        verify(rabbitTemplate).convertAndSend(any(String.class), eq("creneau.libere"), any(Object.class));
    }
}
