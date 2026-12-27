package tn.esprit.dentalcare.coordination.ia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.messaging.LaboEvent;
import tn.esprit.dentalcare.coordination.messaging.LaboEventListener;
import tn.esprit.dentalcare.coordination.service.AuditService;
import tn.esprit.dentalcare.coordination.service.PropositionService;

/** L'agent Laboratoire parle à un faux Ollama en HTTP : réponse valide, inventée, trop lente, serveur en panne. */
@SpringBootTest(properties = {"dentalcare.ia.enabled=true", "dentalcare.ia.delai=1s"})
@DirtiesContext
class AgentLaboratoireTest {

    private static final LocalDate NOUVELLE_DATE = LocalDate.now().plusDays(7);
    private static final LocalDateTime POSE = LocalDate.now().plusDays(2).atTime(15, 0);
    private static final Creneau REGLE = new Creneau(NOUVELLE_DATE.atTime(9, 0), 1L);
    private static final Creneau MATIN = new Creneau(NOUVELLE_DATE.plusDays(1).atTime(9, 0), 1L);
    private static final Creneau APRES_MIDI = new Creneau(NOUVELLE_DATE.plusDays(1).atTime(15, 0), 2L);

    private static final List<String> recues = new CopyOnWriteArrayList<>();
    private static final HttpServer ollama = demarrer();
    private static volatile int statut;
    private static volatile long attente;
    private static volatile String reponse;

    @Autowired
    private LaboEventListener labo;

    @Autowired
    private PropositionService propositions;

    @Autowired
    private AuditService audit;

    @Autowired
    private Resilience4JCircuitBreakerFactory disjoncteurs;

    @MockitoBean
    private AgendaPort agenda;

    private static HttpServer demarrer() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.setExecutor(Executors.newCachedThreadPool());
            s.createContext("/api/chat", echange -> {
                recues.add(new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                try {
                    Thread.sleep(attente);
                } catch (InterruptedException ignore) {
                    Thread.currentThread().interrupt();
                }
                byte[] octets = """
                        {"model":"test","created_at":"2026-12-27T10:00:00Z","done":true,
                         "message":{"role":"assistant","content":"%s"}}"""
                        .formatted(reponse.replace("\"", "\\\"")).getBytes(StandardCharsets.UTF_8);
                echange.getResponseHeaders().add("Content-Type", "application/json");
                echange.sendResponseHeaders(statut, octets.length);
                echange.getResponseBody().write(octets);
                echange.close();
            });
            s.start();
            return s;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @DynamicPropertySource
    static void adresse(DynamicPropertyRegistry registre) {
        registre.add("spring.ai.ollama.base-url", () -> "http://localhost:" + ollama.getAddress().getPort());
    }

    @AfterAll
    static void arreter() {
        ollama.stop(0);
    }

    @BeforeEach
    void preparer() {
        recues.clear();
        statut = 200;
        attente = 0;
        reponse = "{\"creneau\": 2, \"critere\": \"MEME_MOMENT\"}";
        disjoncteurs.getCircuitBreakerRegistry().getAllCircuitBreakers().forEach(d -> d.reset());
    }

    private PropositionResponse retard(String patient) {
        when(agenda.rendezVousDeLEtape(patient, 34L)).thenReturn(Optional.of(new RendezVous(5L, "POSE_COURONNE", POSE, "PRAT-001")));
        when(agenda.premierCreneau("POSE_COURONNE", "PRAT-001", NOUVELLE_DATE)).thenReturn(Optional.of(REGLE));
        when(agenda.creneauxLibres("POSE_COURONNE", "PRAT-001", NOUVELLE_DATE.plusDays(1))).thenAnswer(appel -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(), "aucune transaction pendant l'appel au modèle");
            return List.of(MATIN, APRES_MIDI);
        });
        labo.onLaboEvent(evenement(patient));
        List<PropositionResponse> creees = de(patient);
        assertEquals(1, creees.size());
        return creees.get(0);
    }

    private static LaboEvent evenement(String patient) {
        return new LaboEvent("prothese.en.retard", 12L, 34L, patient, "Couronne dent 36",
                LocalDate.now().minusDays(1), NOUVELLE_DATE, LocalDateTime.now());
    }

    private List<PropositionResponse> de(String patient) {
        return propositions.lister(null).stream().filter(p -> p.patientId().equals(patient)).toList();
    }

    private void approuverEtVerifier(PropositionResponse proposition, Creneau attendu) {
        verify(agenda, never()).deplacer(anyLong(), any(), any());
        propositions.decider(proposition.id(), StatutProposition.APPROUVEE, "ahmed");
        verify(agenda).deplacer(5L, attendu.debut(), attendu.fauteuilId());
    }

    private void vientDeLaRegle(PropositionResponse proposition) {
        assertEquals(OrigineProposition.REGLE, proposition.origine());
        approuverEtVerifier(proposition, REGLE);
    }

    @Test
    void uneReponseValideDonneUnePropositionIA() {
        PropositionResponse proposition = retard("P-IA-OK");

        assertEquals(OrigineProposition.IA, proposition.origine());
        assertEquals("Même moment de la journée que le rendez-vous actuel (après-midi), 1 jour après la nouvelle date.",
                proposition.raison());
        assertEquals(StatutProposition.EN_ATTENTE, proposition.statut());
        assertTrue(audit.lister().stream().anyMatch(a -> proposition.id().equals(a.propositionId())
                && a.detail().contains("IA") && a.detail().contains(proposition.raison())));
        assertFalse(recues.get(0).contains("P-IA-OK"), "le modèle ne reçoit pas l'identité du patient");
        approuverEtVerifier(proposition, APRES_MIDI);
    }

    @Test
    void unCreneauInventeEstRefuse_laRegleLeRemplace() {
        reponse = "{\"creneau\": 99, \"critere\": \"MEME_MOMENT\"}";
        vientDeLaRegle(retard("P-IA-INVENTE"));
        assertEquals(1, recues.size());
    }

    @Test
    void unCritereFauxEstRefuse_memeSiLeCreneauExiste() {
        reponse = "{\"creneau\": 1, \"critere\": \"MEME_MOMENT\"}"; // le créneau 1 est le matin, la pose l'après-midi
        vientDeLaRegle(retard("P-IA-FAUX"));
    }

    @Test
    void uneReponseIllisibleEstRefusee() {
        reponse = "Je propose jeudi.";
        vientDeLaRegle(retard("P-IA-TEXTE"));
    }

    @Test
    void unModeleTropLentEstAbandonne() {
        attente = 3000;
        long debut = System.currentTimeMillis();
        PropositionResponse proposition = retard("P-IA-LENT");
        assertTrue(System.currentTimeMillis() - debut < 2500);
        vientDeLaRegle(proposition);
    }

    @Test
    void ollamaEnPanne_puisLeCircuitSOuvre() {
        statut = 500;
        long debut = System.currentTimeMillis();
        vientDeLaRegle(retard("P-IA-PANNE-1"));
        assertTrue(System.currentTimeMillis() - debut < 900, "la panne est connue tout de suite, sans nouvel essai caché");
        assertEquals(OrigineProposition.REGLE, retard("P-IA-PANNE-2").origine());
        int appels = recues.size();
        assertEquals(2, appels, "un seul essai par message");
        assertEquals(OrigineProposition.REGLE, retard("P-IA-PANNE-3").origine());
        assertEquals(appels, recues.size(), "circuit ouvert : Ollama n'est plus appelé");
    }

    @Test
    void unSeulEchecNOuvrePasLeCircuit() {
        assertEquals(OrigineProposition.IA, retard("P-IA-1").origine());
        statut = 500;
        assertEquals(OrigineProposition.REGLE, retard("P-IA-2").origine());
        statut = 200;
        assertEquals(OrigineProposition.IA, retard("P-IA-3").origine(), "Ollama est revenu : l'agent est utilisé de nouveau");
    }

    @Test
    void unMessageRecuDeuxFoisNAppelleLeModeleQuUneFois() {
        LaboEvent event = evenement("P-IA-DOUBLE");
        when(agenda.rendezVousDeLEtape("P-IA-DOUBLE", 34L)).thenReturn(Optional.of(new RendezVous(5L, "POSE_COURONNE", POSE, "PRAT-001")));
        when(agenda.creneauxLibres(any(), any(), any())).thenReturn(List.of(MATIN, APRES_MIDI));
        labo.onLaboEvent(event);
        labo.onLaboEvent(event);
        assertEquals(1, de("P-IA-DOUBLE").size());
        assertEquals(1, recues.size());
    }
}
