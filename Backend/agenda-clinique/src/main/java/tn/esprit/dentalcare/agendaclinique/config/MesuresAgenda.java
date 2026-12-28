package tn.esprit.dentalcare.agendaclinique.config;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.agendaclinique.domain.StatutInscription;
import tn.esprit.dentalcare.agendaclinique.domain.StatutRdv;
import tn.esprit.dentalcare.agendaclinique.repository.InscriptionAttenteRepository;
import tn.esprit.dentalcare.agendaclinique.repository.RendezVousRepository;

/**
 * Mesures métier de l'agenda, lues par Prometheus sur /actuator/prometheus. Chaque lecture compte les
 * lignes dans la base : la valeur est juste après un redémarrage, ou si deux exemplaires du service tournent.
 * Les doubles réservations refusées n'ont pas besoin de mesure ici : ce sont les réponses 409 de /api/rdv.
 */
@Component
public class MesuresAgenda implements MeterBinder {

    private final RendezVousRepository rendezVous;
    private final InscriptionAttenteRepository listeAttente;

    public MesuresAgenda(RendezVousRepository rendezVous, InscriptionAttenteRepository listeAttente) {
        this.rendezVous = rendezVous;
        this.listeAttente = listeAttente;
    }

    @Override
    public void bindTo(MeterRegistry registre) {
        for (StatutRdv statut : StatutRdv.values()) {
            Gauge.builder("dentalcare.agenda.rendez.vous", rendezVous, r -> r.countByStatut(statut))
                    .description("Rendez-vous par statut")
                    .tag("statut", statut.name())
                    .register(registre);
        }
        Gauge.builder("dentalcare.agenda.urgences", rendezVous, r -> r.countByStatutAndUrgenceTrue(StatutRdv.CONFIRME))
                .description("Rendez-vous d'urgence confirmés")
                .register(registre);
        Gauge.builder("dentalcare.agenda.liste.attente", listeAttente, l -> l.countByStatut(StatutInscription.EN_ATTENTE))
                .description("Patients en liste d'attente")
                .register(registre);
    }
}
