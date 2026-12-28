package tn.esprit.dentalcare.coordination.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.coordination.client.AgendaIndisponibleException;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.domain.TypeProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.ConversationResponse;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.service.AssistantService;
import tn.esprit.dentalcare.coordination.service.AuditService;
import tn.esprit.dentalcare.coordination.service.PropositionService;

/** Événements reçus du laboratoire, de l'agenda et du suivi. L'agenda appelé par Feign est simulé. */
@SpringBootTest
class EvenementsTest {

    private static final LocalDate NOUVELLE_DATE = LocalDate.now().plusDays(7);
    private static final LocalDateTime POSE = LocalDate.now().plusDays(2).atTime(9, 0);
    private static final LocalDateTime LIBRE = NOUVELLE_DATE.atTime(10, 0);

    @Autowired
    private LaboEventListener labo;

    @Autowired
    private AgendaEventListener agendaListener;

    @Autowired
    private SuiviEventListener suivi;

    @Autowired
    private PropositionService propositions;

    @Autowired
    private AssistantService assistant;

    @Autowired
    private AuditService audit;

    @Autowired
    private List<Binding> bindings;

    @MockitoBean
    private AgendaPort agenda;

    private static LaboEvent evenementLabo(String type, String patient) {
        return new LaboEvent(type, 12L, 34L, patient, "Couronne dent 36", LocalDate.now().minusDays(1), NOUVELLE_DATE, LocalDateTime.now());
    }

    private List<PropositionResponse> de(String patient) {
        return propositions.lister(null).stream().filter(p -> p.patientId().equals(patient)).toList();
    }

    private String messages(String patient) {
        return assistant.lister().stream().filter(c -> c.patientId().equals(patient))
                .map(ConversationResponse::id).map(assistant::detail)
                .flatMap(c -> c.messages().stream()).map(m -> m.contenu()).collect(Collectors.joining("|"));
    }

    private long audits(String action, String texte) {
        return audit.lister().stream().filter(a -> a.action().equals(action) && a.detail().contains(texte)).count();
    }

    private PropositionResponse poseAReporter(String patient) {
        when(agenda.rendezVousDeLEtape(patient, 34L)).thenReturn(Optional.of(new RendezVous(5L, "POSE_COURONNE", POSE, "PRAT-001")));
        when(agenda.premierCreneau("POSE_COURONNE", "PRAT-001", NOUVELLE_DATE)).thenReturn(Optional.of(new Creneau(LIBRE, 2L)));
        labo.onLaboEvent(evenementLabo("prothese.en.retard", patient));
        return de(patient).get(0);
    }

    // ------------------------------------------------------------------ laboratoire

    @Test
    void uneProthesePreteEcritDansLaConversationUneSeuleFois() {
        LaboEvent prete = evenementLabo("prothese.prete", "P-PRETE");
        labo.onLaboEvent(prete);
        labo.onLaboEvent(prete);

        assertEquals(1, messages("P-PRETE").split("Couronne dent 36", -1).length - 1);
        assertEquals(1, audits("PROTHESE_PRETE", "Couronne dent 36"));
        assertEquals(0, de("P-PRETE").size());
    }

    @Test
    void retard_approuverLaPropositionDeplaceVraimentLeRendezVous() {
        PropositionResponse proposition = poseAReporter("P-RETARD");
        assertEquals("Reporter la pose", proposition.titre());
        assertEquals(TypeProposition.REPORTER_POSE, proposition.type());
        assertEquals(StatutProposition.EN_ATTENTE, proposition.statut());
        verify(agenda, never()).deplacer(anyLong(), any(), any());

        PropositionResponse approuvee = propositions.decider(proposition.id(), StatutProposition.APPROUVEE, "ahmed");

        verify(agenda).deplacer(5L, LIBRE, 2L);
        assertEquals(StatutProposition.APPROUVEE, approuvee.statut());
        assertTrue(approuvee.resultat().contains("déplacé"));
    }

    @Test
    void retard_siLeDeplacementEchoueLaPropositionResteEnAttente() {
        PropositionResponse proposition = poseAReporter("P-ECHEC");

        doThrow(new IllegalStateException("créneau pris")).when(agenda).deplacer(eq(5L), any(), any());
        assertThrows(IllegalStateException.class, () -> propositions.decider(proposition.id(), StatutProposition.APPROUVEE, "ahmed"));
        assertEquals(StatutProposition.EN_ATTENTE, propositions.trouver(proposition.id()).statut());

        doThrow(new AgendaIndisponibleException()).when(agenda).deplacer(eq(5L), any(), any());
        assertThrows(AgendaIndisponibleException.class, () -> propositions.decider(proposition.id(), StatutProposition.APPROUVEE, "ahmed"));
        assertEquals(StatutProposition.EN_ATTENTE, propositions.trouver(proposition.id()).statut());

        assertEquals(StatutProposition.REJETEE, propositions.decider(proposition.id(), StatutProposition.REJETEE, "ahmed").statut());
    }

    @Test
    void retard_sansRendezVousOuSansAgendaOnRelanceLeLaboratoire() {
        when(agenda.rendezVousDeLEtape("P-SANS-RDV", 34L)).thenReturn(Optional.empty());
        labo.onLaboEvent(evenementLabo("prothese.en.retard", "P-SANS-RDV"));
        when(agenda.rendezVousDeLEtape("P-PANNE", 34L)).thenThrow(new AgendaIndisponibleException());
        labo.onLaboEvent(evenementLabo("prothese.en.retard", "P-PANNE"));

        for (String patient : List.of("P-SANS-RDV", "P-PANNE")) {
            assertEquals(TypeProposition.RELANCER_LABORATOIRE, de(patient).get(0).type());
            propositions.decider(de(patient).get(0).id(), StatutProposition.APPROUVEE, "ahmed");
        }
        verify(agenda, never()).deplacer(anyLong(), any(), any());
    }

    // ------------------------------------------------------------------ agenda

    @Test
    void unCreneauOffertProposeDePrevenirLePatient_sinonSeulementLAudit() {
        LocalDateTime maintenant = LocalDateTime.now();
        AgendaEvent offert = new AgendaEvent("creneau.libere", 71L, "DETARTRAGE", POSE, "P-OFFRE", maintenant.plusMinutes(15), maintenant);
        agendaListener.onAgendaEvent(offert);
        agendaListener.onAgendaEvent(offert);
        int avant = propositions.lister(null).size();
        agendaListener.onAgendaEvent(new AgendaEvent("creneau.libere", 72L, "DETARTRAGE", POSE, null, null, maintenant));

        assertEquals(List.of("Prévenir le patient"), de("P-OFFRE").stream().map(PropositionResponse::titre).toList());
        assertEquals(avant, propositions.lister(null).size());
        assertEquals(2, audits("CRENEAU_LIBERE", "detartrage"));
    }

    // ------------------------------------------------------------------ suivi

    @Test
    void uneComplicationPrevientLeDentiste() {
        SuiviEvent event = new SuiviEvent("suivi.complication.suspectee", 81L, "P-COMPL", 3, "Douleur 8 à J+3 (seuil 7)", LocalDateTime.now());
        suivi.onSuiviEvent(event);
        suivi.onSuiviEvent(event);

        assertTrue(messages("P-COMPL").contains("Douleur 8 à J+3"));
        assertEquals(1, audits("COMPLICATION_SUSPECTEE", "Douleur 8"));
    }

    @Test
    void unPatientSansReponseEstARelancer() {
        SuiviEvent event = new SuiviEvent("suivi.patient.sans.reponse", 82L, "P-SILENCE", 1, "Aucune réponse au contrôle J+1", LocalDateTime.now());
        suivi.onSuiviEvent(event);
        suivi.onSuiviEvent(event);

        assertEquals(List.of("Relancer le patient"), de("P-SILENCE").stream().map(PropositionResponse::titre).toList());
    }

    @Test
    void uneQueueParProducteur() {
        assertEquals(Map.of(
                "coordination.labo", List.of("prothese.en.retard", "prothese.prete"),
                "coordination.agenda", List.of("creneau.libere"),
                "coordination.suivi", List.of("suivi.complication.suspectee", "suivi.controle.prevu", "suivi.patient.sans.reponse")),
                bindings.stream().sorted((a, b) -> a.getRoutingKey().compareTo(b.getRoutingKey()))
                        .collect(Collectors.groupingBy(Binding::getDestination,
                                Collectors.mapping(Binding::getRoutingKey, Collectors.toList()))));
    }
}
