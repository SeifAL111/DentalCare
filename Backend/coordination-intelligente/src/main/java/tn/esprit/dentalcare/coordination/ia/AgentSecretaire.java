package tn.esprit.dentalcare.coordination.ia;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

/**
 * Agent Secrétaire : lit le message d'un patient et le range dans une liste fermée (changer de date, ne vient plus,
 * question). Il ne voit ni le nom du patient ni l'agenda, et ne fait rien : Java cherche le créneau
 * (voir SecretariatService) et une personne approuve.
 */
@Component
public class AgentSecretaire {

    public enum Demande {
        CHANGER_DATE,
        NE_VIENT_PLUS,
        QUESTION_OU_INFO
    }

    public enum Moment {
        MATIN,
        APRES_MIDI,
        INDIFFERENT
    }

    /** Réponse demandée au modèle, en JSON. */
    public record Lecture(Demande demande, Moment moment) {
    }

    private static final Logger log = LoggerFactory.getLogger(AgentSecretaire.class);
    private static final Pattern MATIN = Pattern.compile("matin", Pattern.CASE_INSENSITIVE);
    private static final Pattern APRES_MIDI = Pattern.compile("apr[eè]s[- ]midi|soir|fin de journée|apr[eè]s 1\\d ?h",
            Pattern.CASE_INSENSITIVE);

    private static final String CONSIGNE = """
            Tu lis un message reçu par le secrétariat d'une clinique dentaire et tu le classes.
            CHANGER_DATE : le patient veut une autre date ou une autre heure, ou il ne peut pas venir ce jour-là.
            NE_VIENT_PLUS : le patient annule et ne veut pas d'autre date.
            QUESTION_OU_INFO : tout le reste. Une question, un prix, un horaire, un merci, une confirmation, une information.
            moment : MATIN ou APRES_MIDI si le patient demande ce moment pour la nouvelle date, sinon INDIFFERENT.""";

    /** Un petit modèle apprend mieux avec des exemples qu'avec une longue consigne. */
    private static final List<Message> EXEMPLES = List.of(
            new UserMessage("Je ne suis pas libre lundi, un autre jour ?"), reponse(Demande.CHANGER_DATE, Moment.INDIFFERENT),
            new UserMessage("Combien coûte une couronne ?"), reponse(Demande.QUESTION_OU_INFO, Moment.INDIFFERENT),
            new UserMessage("Peut-on décaler, plutôt le matin ?"), reponse(Demande.CHANGER_DATE, Moment.MATIN),
            new UserMessage("Merci, à demain."), reponse(Demande.QUESTION_OU_INFO, Moment.INDIFFERENT),
            new UserMessage("Je ne veux plus venir."), reponse(Demande.NE_VIENT_PLUS, Moment.INDIFFERENT),
            new UserMessage("À quelle adresse êtes-vous ?"), reponse(Demande.QUESTION_OU_INFO, Moment.INDIFFERENT),
            new UserMessage("Je travaille ce jour-là, avez-vous une place l'après-midi ?"), reponse(Demande.CHANGER_DATE, Moment.APRES_MIDI),
            new UserMessage("Annulez mon rendez-vous."), reponse(Demande.NE_VIENT_PLUS, Moment.INDIFFERENT),
            new UserMessage("J'ai changé d'adresse."), reponse(Demande.QUESTION_OU_INFO, Moment.INDIFFERENT),
            new UserMessage("Je confirme mon rendez-vous de mardi."), reponse(Demande.QUESTION_OU_INFO, Moment.INDIFFERENT));

    private final ChatClient modele;
    private final CircuitBreaker disjoncteur;
    private final boolean actif;

    public AgentSecretaire(ChatClient.Builder modele, CircuitBreakerFactory<?, ?> disjoncteurs,
                           @Value("${dentalcare.ia.enabled:true}") boolean actif) {
        this.modele = modele.defaultSystem(CONSIGNE).build();
        this.disjoncteur = disjoncteurs.create(AgentLaboratoire.DISJONCTEUR); // le même modèle, donc le même disjoncteur
        this.actif = actif;
    }

    /** Vide si l'agent est désactivé, ou si le modèle n'a pas bien répondu : la règle fixe prend le relais. */
    public Optional<Lecture> lire(String message) {
        if (!actif) {
            return Optional.empty();
        }
        long debut = System.currentTimeMillis();
        return disjoncteur.run(() -> {
            Lecture lecture = verifier(modele.prompt()
                    .messages(EXEMPLES)
                    .user(u -> u.text("{message}").param("message", message))
                    .call()
                    .entity(Lecture.class, reponse -> reponse.useProviderStructuredOutput()), message);
            log.info("[IA] message patient : {} en {} ms", lecture, System.currentTimeMillis() - debut);
            return Optional.of(lecture);
        }, erreur -> {
            log.warn("[IA] message patient : pas de réponse utilisable après {} ms, la règle prend le relais ({})",
                    System.currentTimeMillis() - debut, erreur.toString());
            return Optional.empty();
        });
    }

    /** Un moment que le patient n'a pas écrit est ignoré. */
    private static Lecture verifier(Lecture lecture, String message) {
        if (lecture == null || lecture.demande() == null) {
            throw new IllegalArgumentException("réponse hors de la liste : " + lecture);
        }
        boolean ecrit = lecture.moment() == Moment.MATIN && MATIN.matcher(message).find()
                || lecture.moment() == Moment.APRES_MIDI && APRES_MIDI.matcher(message).find();
        return ecrit ? lecture : new Lecture(lecture.demande(), Moment.INDIFFERENT);
    }

    /** La règle fixe : quelques mots. Utilisée quand le modèle ne répond pas. */
    public static Lecture parRegle(String message) {
        String texte = message.toLowerCase();
        Moment moment = APRES_MIDI.matcher(texte).find() ? Moment.APRES_MIDI
                : MATIN.matcher(texte).find() ? Moment.MATIN : Moment.INDIFFERENT;
        if (texte.matches("(?s).*(annul|supprim|ne viendrai pas|ne veux plus).*")) {
            return new Lecture(Demande.NE_VIENT_PLUS, Moment.INDIFFERENT);
        }
        if (texte.matches("(?s).*(déplac|deplac|report|décal|decal|repouss|autre (jour|date|créneau|heure)|empêchement|pas (libre|disponible)).*")) {
            return new Lecture(Demande.CHANGER_DATE, moment);
        }
        return new Lecture(Demande.QUESTION_OU_INFO, Moment.INDIFFERENT);
    }

    private static AssistantMessage reponse(Demande demande, Moment moment) {
        return new AssistantMessage("{\"demande\": \"" + demande + "\", \"moment\": \"" + moment + "\"}");
    }
}
