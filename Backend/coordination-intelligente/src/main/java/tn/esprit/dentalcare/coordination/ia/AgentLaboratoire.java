package tn.esprit.dentalcare.coordination.ia;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.coordination.client.AgendaPort;
import tn.esprit.dentalcare.coordination.client.AgendaPort.Creneau;
import tn.esprit.dentalcare.coordination.client.AgendaPort.RendezVous;
import tn.esprit.dentalcare.coordination.messaging.LaboEvent;

/**
 * Agent Laboratoire : une prothèse est en retard, un modèle de langage local (Ollama, avec Spring AI) choisit le
 * nouveau rendez-vous de pose parmi les créneaux vraiment libres.
 * <ul>
 *   <li>Il lit seulement : Java lit l'agenda, puis donne la liste au modèle.</li>
 *   <li>Il ne décide pas : sa réponse devient une proposition, qu'une personne approuve ou refuse.</li>
 *   <li>Java vérifie sa réponse. Si elle est fausse, trop lente ou absente, la règle fixe prend le relais.</li>
 * </ul>
 */
@Component
public class AgentLaboratoire {

    static final String DISJONCTEUR = "ollama";

    private static final Logger log = LoggerFactory.getLogger(AgentLaboratoire.class);
    private static final DateTimeFormatter JOUR_HEURE = DateTimeFormatter.ofPattern("EEEE d MMMM 'à' HH:mm", Locale.FRENCH);
    private static final int CHOIX_MAX = 8;

    private static final String CONSIGNE = """
            Tu aides le secrétariat d'une clinique dentaire. Une prothèse est en retard : il faut déplacer le rendez-vous de pose.
            Choisis UN créneau dans la liste numérotée, sans rien inventer.
            Prends d'abord un créneau « même moment de la journée : oui ». S'il y en a plusieurs, prends celui avec l'attente la plus courte.
            S'il n'y en a aucun, prends le créneau avec l'attente la plus courte.
            Réponds avec le numéro du créneau et le critère de ton choix :
            MEME_MOMENT si la ligne choisie dit « même moment de la journée : oui », sinon ATTENTE_COURTE.""";

    /** Le modèle choisit un critère dans cette liste : Java peut vérifier qu'il est vrai, contrairement à une phrase libre. */
    enum Critere {
        MEME_MOMENT,
        ATTENTE_COURTE
    }

    /** Réponse demandée au modèle, en JSON. */
    record Choix(Integer creneau, Critere critere) {
    }

    /** Réponse vérifiée. */
    public record Conseil(Creneau creneau, String raison) {
    }

    private final AgendaPort agenda;
    private final ChatClient modele;
    private final CircuitBreaker disjoncteur;
    private final boolean actif;

    public AgentLaboratoire(AgendaPort agenda, ChatClient.Builder modele, CircuitBreakerFactory<?, ?> disjoncteurs,
                            @Value("${dentalcare.ia.enabled:true}") boolean actif) {
        this.agenda = agenda;
        this.modele = modele.defaultSystem(CONSIGNE).build();
        this.disjoncteur = disjoncteurs.create(DISJONCTEUR);
        this.actif = actif;
    }

    /** Vide si l'agent est désactivé, s'il n'y a pas de choix à faire, ou si le modèle n'a pas bien répondu. */
    public Optional<Conseil> choisir(LaboEvent retard, RendezVous pose) {
        if (!actif) {
            return Optional.empty();
        }
        List<Creneau> choix = unParDemiJournee(
                agenda.creneauxLibres(pose.acteCode(), pose.praticienId(), retard.nouvelleDate().plusDays(1)));
        if (choix.isEmpty()) {
            return Optional.empty();
        }
        long debut = System.currentTimeMillis();
        return disjoncteur.run(() -> {
            Conseil conseil = verifier(demander(retard, pose, choix), retard, pose, choix);
            log.info("[IA] commande {} : {} en {} ms ({})", retard.commandeId(), conseil.creneau().debut(),
                    System.currentTimeMillis() - debut, conseil.raison());
            return Optional.of(conseil);
        }, erreur -> {
            log.warn("[IA] commande {} : pas de réponse utilisable après {} ms, la règle prend le relais ({})",
                    retard.commandeId(), System.currentTimeMillis() - debut, erreur.toString());
            return Optional.empty();
        });
    }

    /** Aucune identité ni donnée médicale : seulement la prothèse, les dates et les créneaux. */
    private Choix demander(LaboEvent retard, RendezVous pose, List<Creneau> choix) {
        StringBuilder question = new StringBuilder()
                .append("Prothèse prête le : ").append(retard.nouvelleDate()).append('\n')
                .append("Rendez-vous actuel : ").append(decrire(pose.debut())).append('\n')
                .append("Créneaux libres :\n");
        for (int i = 0; i < choix.size(); i++) {
            LocalDateTime debut = choix.get(i).debut();
            question.append(i + 1).append(". ").append(decrire(debut))
                    .append(", même moment de la journée : ").append(memeMoment(debut, pose) ? "oui" : "non")
                    .append(", attente : ").append(attente(debut, retard)).append(" jour(s)\n");
        }
        return modele.prompt().user(u -> u.text("{question}").param("question", question.toString()))
                .call()
                .entity(Choix.class, reponse -> reponse.useProviderStructuredOutput());
    }

    /** Le modèle peut se tromper : le créneau doit être dans la liste, et le critère annoncé doit être vrai. */
    private static Conseil verifier(Choix reponse, LaboEvent retard, RendezVous pose, List<Creneau> choix) {
        if (reponse == null || reponse.creneau() == null || reponse.critere() == null
                || reponse.creneau() < 1 || reponse.creneau() > choix.size()) {
            throw new IllegalArgumentException("créneau absent de la liste : " + reponse);
        }
        Creneau creneau = choix.get(reponse.creneau() - 1);
        boolean vrai = switch (reponse.critere()) {
            case MEME_MOMENT -> memeMoment(creneau.debut(), pose);
            case ATTENTE_COURTE -> reponse.creneau() == 1; // la liste va du plus proche au plus lointain
        };
        if (!vrai) {
            throw new IllegalArgumentException("critère faux pour le créneau du " + creneau.debut() + " : " + reponse);
        }
        String critere = switch (reponse.critere()) {
            case MEME_MOMENT -> "Même moment de la journée que le rendez-vous actuel (" + moment(creneau.debut()) + ")";
            case ATTENTE_COURTE -> "Attente la plus courte";
        };
        long jours = attente(creneau.debut(), retard);
        return new Conseil(creneau, critere + ", " + jours + (jours > 1 ? " jours" : " jour") + " après la nouvelle date.");
    }

    private static boolean memeMoment(LocalDateTime debut, RendezVous pose) {
        return moment(debut).equals(moment(pose.debut()));
    }

    private static long attente(LocalDateTime debut, LaboEvent retard) {
        return ChronoUnit.DAYS.between(retard.nouvelleDate(), debut.toLocalDate());
    }

    private static String moment(LocalDateTime debut) {
        return debut.getHour() < 12 ? "matin" : "après-midi";
    }

    private static String decrire(LocalDateTime debut) {
        return debut.format(JOUR_HEURE) + " (" + moment(debut) + ")";
    }

    /** L'agenda renvoie un créneau tous les quarts d'heure : on garde le premier de chaque demi-journée. */
    private static List<Creneau> unParDemiJournee(List<Creneau> libres) {
        Set<String> vues = new HashSet<>();
        List<Creneau> choix = new ArrayList<>();
        for (Creneau c : libres) {
            if (choix.size() < CHOIX_MAX && vues.add(c.debut().toLocalDate() + moment(c.debut()))) {
                choix.add(c);
            }
        }
        return choix;
    }
}
