package tn.esprit.dentalcare.coordination.ia;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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
import tn.esprit.dentalcare.coordination.client.PlanPort.Etape;

/**
 * Agent Clinique : transforme la note écrite par le dentiste en liste d'actes. Java refuse la réponse si elle
 * ajoute ou oublie une dent ou un acte. Il n'y a pas de règle de secours : sans réponse sûre, le dentiste
 * écrit le plan à la main.
 */
@Component
public class AgentClinique {

    public enum Acte {
        DETARTRAGE,
        DEVIT,
        EMPREINTE,
        POSE_COURONNE,
        EXTRACTION
    }

    /** Une ligne de la réponse du modèle ; dent = 0 pour un acte sur toute la bouche. */
    public record Ligne(Acte acte, Integer dent) {
    }

    /** Réponse demandée au modèle, en JSON. */
    public record PlanLu(List<Ligne> etapes) {
    }

    private static final Logger log = LoggerFactory.getLogger(AgentClinique.class);
    private static final Pattern NUMERO = Pattern.compile("\\b\\d{2}\\b");

    /** Ces mots parlent d'un acte à ne pas faire, ou déjà fait : Java ne peut plus vérifier la réponse. */
    private static final Pattern PAS_A_FAIRE =
            Pattern.compile("\\b(pas|plus|sans|aucune?|rien|ni|non|jamais|deja|eviter|garde[rz]?|inutile|annule[rz]?)\\b");

    /** Les mots qui prouvent un acte, cherchés sans accents. */
    private static final Map<Acte, Pattern> MOTS = Map.of(
            Acte.DETARTRAGE, Pattern.compile("detart|tartre|nettoy"),
            Acte.DEVIT, Pattern.compile("devital|canal|canaux|endodon"),
            Acte.EMPREINTE, Pattern.compile("empreinte"),
            Acte.POSE_COURONNE, Pattern.compile("couronne"),
            Acte.EXTRACTION, Pattern.compile("extrac|extrai|arrach|enlev|avulsion|retire"));

    private static final String CONSIGNE = """
            Tu transformes la note d'un dentiste en liste d'actes, dans l'ordre où ils seront faits.
            Codes : DETARTRAGE (nettoyage du tartre, sans dent), DEVIT (dévitalisation, traitement de canal), \
            EMPREINTE (prise d'empreinte), POSE_COURONNE (pose d'une couronne), EXTRACTION (arracher, enlever une dent).
            Chaque acte a son numéro de dent, sauf DETARTRAGE : dent = 0. \
            N'ajoute jamais un acte ou une dent qui n'est pas dans la note.""";

    private static final List<Message> EXEMPLES = List.of(
            new UserMessage("Détartrage puis extraction de la 47."), reponse("DETARTRAGE 0", "EXTRACTION 47"),
            new UserMessage("Dévitaliser la 14, puis empreinte et couronne sur la 14."), reponse("DEVIT 14", "EMPREINTE 14", "POSE_COURONNE 14"),
            new UserMessage("Contrôle et nettoyage."), reponse("DETARTRAGE 0"),
            new UserMessage("Extraire la 18 et la 48."), reponse("EXTRACTION 18", "EXTRACTION 48"),
            new UserMessage("Canal de la 26."), reponse("DEVIT 26"),
            new UserMessage("Poser la couronne de la 45."), reponse("POSE_COURONNE 45"));

    private final ChatClient modele;
    private final CircuitBreaker disjoncteur;
    private final boolean actif;

    public AgentClinique(ChatClient.Builder modele, CircuitBreakerFactory<?, ?> disjoncteurs,
                         @Value("${dentalcare.ia.enabled:true}") boolean actif) {
        this.modele = modele.defaultSystem(CONSIGNE).build();
        this.disjoncteur = disjoncteurs.create(AgentLaboratoire.DISJONCTEUR);
        this.actif = actif;
    }

    /** Vide si la note n'est pas claire, si la réponse est refusée par Java, ou si le modèle est arrêté. */
    public Optional<List<Etape>> lire(String note) {
        if (!actif) {
            return Optional.empty();
        }
        if (PAS_A_FAIRE.matcher(sansAccents(note)).find()) {
            log.info("[IA] note du dentiste : négation ou acte déjà fait, le modèle n'est pas appelé");
            return Optional.empty();
        }
        long debut = System.currentTimeMillis();
        PlanLu lu = disjoncteur.run(() -> modele.prompt()
                .messages(EXEMPLES)
                .user(u -> u.text("{note}").param("note", note))
                .call()
                .entity(PlanLu.class, reponse -> reponse.useProviderStructuredOutput()), erreur -> {
            log.warn("[IA] note du dentiste : pas de réponse utilisable ({})", erreur.toString());
            return null;
        });
        Optional<List<Etape>> plan = lu == null ? Optional.empty() : verifier(lu, note);
        log.info("[IA] note du dentiste : {} en {} ms", plan.isPresent() ? plan.get() : "refusée par Java " + lu,
                System.currentTimeMillis() - debut);
        return plan;
    }

    /** Un refus ici n'est pas une panne : il ne compte pas dans le disjoncteur. */
    static Optional<List<Etape>> verifier(PlanLu lu, String note) {
        if (lu.etapes() == null || lu.etapes().isEmpty()
                || lu.etapes().stream().anyMatch(l -> l.acte() == null || l.acte() != Acte.DETARTRAGE && l.dent() == null)) {
            return Optional.empty();
        }
        Set<Integer> dentsDeLaNote = NUMERO.matcher(note).results().map(r -> Integer.valueOf(r.group())).collect(Collectors.toSet());
        Set<Integer> dentsDuPlan = lu.etapes().stream().filter(l -> l.acte() != Acte.DETARTRAGE).map(Ligne::dent).collect(Collectors.toSet());
        Set<Acte> actesDuPlan = lu.etapes().stream().map(Ligne::acte).collect(Collectors.toSet());
        String texte = sansAccents(note);
        Set<Acte> actesDeLaNote = MOTS.entrySet().stream().filter(m -> m.getValue().matcher(texte).find())
                .map(Map.Entry::getKey).collect(Collectors.toSet());
        if (!dentsDuPlan.equals(dentsDeLaNote) || !dentsDuPlan.stream().allMatch(AgentClinique::dentFdi)
                || !actesDuPlan.equals(actesDeLaNote)) {
            return Optional.empty();
        }
        Set<Etape> etapes = lu.etapes().stream()
                .map(l -> new Etape(l.acte().name(), l.acte() == Acte.DETARTRAGE ? null : l.dent()))
                .collect(Collectors.toCollection(LinkedHashSet::new)); // sans doublon
        return Optional.of(empreinteAvantCouronne(new ArrayList<>(etapes)));
    }

    private static String sansAccents(String note) {
        return Normalizer.normalize(note.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** Dents d'adulte : de 11 à 18, 21 à 28, 31 à 38 et 41 à 48. */
    private static boolean dentFdi(int dent) {
        return dent / 10 >= 1 && dent / 10 <= 4 && dent % 10 >= 1 && dent % 10 <= 8;
    }

    private static List<Etape> empreinteAvantCouronne(List<Etape> etapes) {
        for (int i = 0; i < etapes.size(); i++) {
            Etape empreinte = new Etape(Acte.EMPREINTE.name(), etapes.get(i).dent());
            if (etapes.get(i).acteCode().equals(Acte.POSE_COURONNE.name()) && etapes.indexOf(empreinte) > i) {
                etapes.remove(empreinte);
                etapes.add(i, empreinte);
            }
        }
        return etapes;
    }

    private static AssistantMessage reponse(String... etapes) {
        return new AssistantMessage(List.of(etapes).stream().map(e -> e.split(" "))
                .map(e -> "{\"acte\": \"" + e[0] + "\", \"dent\": " + e[1] + "}")
                .collect(Collectors.joining(", ", "{\"etapes\": [", "]}")));
    }
}
