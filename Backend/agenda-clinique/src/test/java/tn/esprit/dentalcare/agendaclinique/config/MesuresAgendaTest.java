package tn.esprit.dentalcare.agendaclinique.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tn.esprit.dentalcare.agendaclinique.dto.ListeAttenteDtos.InscriptionRequest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.ReservationRequest;
import tn.esprit.dentalcare.agendaclinique.dto.RendezVousDtos.UrgenceRequest;
import tn.esprit.dentalcare.agendaclinique.repository.FauteuilRepository;
import tn.esprit.dentalcare.agendaclinique.service.ListeAttenteService;
import tn.esprit.dentalcare.agendaclinique.service.RendezVousService;

/** Les mesures lues par Prometheus suivent les vrais rendez-vous de la base. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "agenda.offres.verification-ms=3600000"})
class MesuresAgendaTest {

    @Autowired
    private MeterRegistry registre;

    @Autowired
    private RendezVousService rendezVous;

    @Autowired
    private ListeAttenteService listeAttente;

    @Autowired
    private FauteuilRepository fauteuils;

    private double statut(String statut) {
        return registre.get("dentalcare.agenda.rendez.vous").tag("statut", statut).gauge().value();
    }

    @Test
    void lesMesuresSuiventLesRendezVous() {
        double confirmes = statut("CONFIRME");
        double annules = statut("ANNULE");
        double urgences = registre.get("dentalcare.agenda.urgences").gauge().value();
        double attente = registre.get("dentalcare.agenda.liste.attente").gauge().value();

        LocalDate lundi = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(40);
        Long id = rendezVous.reserver(new ReservationRequest("PAT-MESURE", "PRAT-001",
                fauteuils.findByNumero("F1").orElseThrow().getId(), "DEVIT", lundi.atTime(9, 0), null, null)).id();
        assertEquals(confirmes + 1, statut("CONFIRME"));

        rendezVous.annuler(id);
        assertEquals(confirmes, statut("CONFIRME"));
        assertEquals(annules + 1, statut("ANNULE"));

        rendezVous.reserverUrgence(new UrgenceRequest("PAT-MESURE", null, null, "Douleur"));
        assertEquals(urgences + 1, registre.get("dentalcare.agenda.urgences").gauge().value());

        listeAttente.inscrire(new InscriptionRequest("PAT-MESURE", "DEVIT", null));
        assertEquals(attente + 1, registre.get("dentalcare.agenda.liste.attente").gauge().value());
    }
}
