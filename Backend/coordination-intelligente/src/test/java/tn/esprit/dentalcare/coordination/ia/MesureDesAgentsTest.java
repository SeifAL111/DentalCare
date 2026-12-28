package tn.esprit.dentalcare.coordination.ia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import tn.esprit.dentalcare.coordination.client.PlanPort.Etape;

/**
 * Mesure des agents avec le vrai modèle, sur des textes que les consignes ne contiennent pas. Lancée à la main :
 * MESURE_OLLAMA=http://localhost:11434 mvn test -Dtest=MesureDesAgentsTest
 */
@EnabledIfEnvironmentVariable(named = "MESURE_OLLAMA", matches = "http.*")
@SpringBootTest(properties = {"dentalcare.ia.enabled=true", "dentalcare.ia.delai=30s", "spring.ai.ollama.base-url=${MESURE_OLLAMA}",
        // Les mêmes options que dans l'application
        "spring.ai.ollama.chat.model=qwen2.5:1.5b", "spring.ai.ollama.chat.temperature=0",
        "spring.ai.ollama.chat.num-ctx=2048", "spring.ai.ollama.chat.num-predict=300"})
@DirtiesContext
class MesureDesAgentsTest {

    /** Note, puis plan attendu. */
    private static final List<String> NOTES = List.of(
            "Prévoir un détartrage et la dévitalisation de la 46.", "DETARTRAGE, DEVIT 46",
            "Je retire la 48 et la 38 le même mois.", "EXTRACTION 48, EXTRACTION 38",
            "Traitement canalaire de la 16, empreinte de la 16 et couronne sur la 16.", "DEVIT 16, EMPREINTE 16, POSE_COURONNE 16",
            "Avulsion 28.", "EXTRACTION 28",
            "Patient fumeur, beaucoup de tartre : détartrage à faire.", "DETARTRAGE",
            "Dévitalisation 36, dévitalisation 37, puis couronne sur la 36 après empreinte.", "DEVIT 36, DEVIT 37, EMPREINTE 36, POSE_COURONNE 36",
            "Extraction de la 24, couronne sur la 25 avec empreinte.", "EXTRACTION 24, EMPREINTE 25, POSE_COURONNE 25",
            "La 47 fait mal, je conseille de l'arracher.", "EXTRACTION 47",
            "Canal de la 14 d'abord, détartrage ensuite.", "DEVIT 14, DETARTRAGE",
            "Empreinte sur la 11 et sur la 21, puis les deux couronnes 11 et 21.", "EMPREINTE 11, EMPREINTE 21, POSE_COURONNE 11, POSE_COURONNE 21",
            "Dent de lait restante, rien à faire. Détartrage simple.", "DETARTRAGE",
            "Détartrage, extraction de la 18, extraction de la 28.", "DETARTRAGE, EXTRACTION 18, EXTRACTION 28",
            "Couronne céramique sur la 22.", "POSE_COURONNE 22",
            "Dévitaliser 45 ; empreinte 45 ; couronne 45.", "DEVIT 45, EMPREINTE 45, POSE_COURONNE 45",
            "Extraction de la 35 puis empreinte et couronne sur la 34.", "EXTRACTION 35, EMPREINTE 34, POSE_COURONNE 34",
            "Grosse carie 26, dévitalisation en urgence.", "DEVIT 26",
            "Nettoyage, puis dévitalisation de la 17 et extraction de la 18.", "DETARTRAGE, DEVIT 17, EXTRACTION 18",
            "Prendre l'empreinte de la 44.", "EMPREINTE 44",
            "Enlever la 15 et dévitaliser la 14.", "EXTRACTION 15, DEVIT 14",
            "Couronne provisoire tombée sur la 36 : refaire l'empreinte et poser la couronne.", "EMPREINTE 36, POSE_COURONNE 36",
            "Détartrage puis canaux de la 27.", "DETARTRAGE, DEVIT 27",
            "Extraire la 31, la 41 et la 42.", "EXTRACTION 31, EXTRACTION 41, EXTRACTION 42",
            "On garde la 46, on enlève la 47.", "EXTRACTION 47",
            "Couronne 12, couronne 13, empreinte pour les deux avant.", "EMPREINTE 12, EMPREINTE 13, POSE_COURONNE 12, POSE_COURONNE 13");

    /** Message sans mot d'urgence, puis demande attendue. */
    private static final List<String> MESSAGES = List.of(
            "Bonsoir, changement de programme, je ne suis plus disponible mercredi", "CHANGER_DATE",
            "Pourriez-vous me donner rendez-vous un peu plus tôt, le matin par exemple ?", "CHANGER_DATE",
            "J'ai un examen à la fac le même jour, comment on fait ?", "CHANGER_DATE",
            "Serait-il possible de venir l'après-midi au lieu du matin ?", "CHANGER_DATE",
            "Votre créneau ne m'arrange pas du tout", "CHANGER_DATE",
            "Je suis bloqué au travail aujourd'hui, demain ce serait possible ?", "CHANGER_DATE",
            "Laissez ma place à quelqu'un d'autre, je ne reviens pas", "NE_VIENT_PLUS",
            "Je n'ai plus les moyens, je préfère arrêter là", "NE_VIENT_PLUS",
            "Annulation du rendez-vous du 4 janvier svp", "NE_VIENT_PLUS",
            "Pas la peine de me garder le rendez-vous", "NE_VIENT_PLUS",
            "Y a-t-il un parking ?", "QUESTION_OU_INFO",
            "Le docteur parle-t-il anglais ?", "QUESTION_OU_INFO",
            "Ok c'est noté", "QUESTION_OU_INFO",
            "Puis-je payer en plusieurs fois ?", "QUESTION_OU_INFO",
            "Est-ce que mon mari peut m'accompagner ?", "QUESTION_OU_INFO",
            "Je n'ai pas compris la consigne après le détartrage", "QUESTION_OU_INFO",
            "Dois-je apporter ma radio ?", "QUESTION_OU_INFO",
            "Vous fermez à quelle heure ?", "QUESTION_OU_INFO",
            "Parfait, je serai là à 10h", "QUESTION_OU_INFO");

    @Autowired
    private AgentClinique clinique;

    @Autowired
    private AgentSecretaire secretaire;

    @Test
    void agentClinique() {
        int justes = 0;
        int refusees = 0;
        int faussesDentsOuActes = 0;
        for (int i = 0; i < NOTES.size(); i += 2) {
            Optional<List<Etape>> lu = clinique.lire(NOTES.get(i));
            String plan = lu.map(l -> l.stream().map(e -> e.acteCode() + (e.dent() == null ? "" : " " + e.dent()))
                    .collect(Collectors.joining(", "))).orElse("refusée");
            boolean juste = plan.equals(NOTES.get(i + 1));
            justes += juste ? 1 : 0;
            refusees += lu.isEmpty() ? 1 : 0;
            faussesDentsOuActes += lu.isPresent() && !trier(plan).equals(trier(NOTES.get(i + 1))) ? 1 : 0;
            if (!juste) {
                System.out.println("MESURE " + NOTES.get(i) + " -> " + plan);
            }
        }
        System.out.println("MESURE clinique : " + justes + " justes, " + refusees + " refusées, " + faussesDentsOuActes
                + " avec un acte ou une dent faux, sur " + NOTES.size() / 2);
        assertEquals(0, faussesDentsOuActes);
        assertTrue(justes >= NOTES.size() / 2 * 0.7);
    }

    private static List<String> trier(String plan) {
        return List.of(plan.split(", ")).stream().sorted().toList();
    }

    @Test
    void agentSecretaire() {
        int justes = 0;
        for (int i = 0; i < MESSAGES.size(); i += 2) {
            String lu = secretaire.lire(MESSAGES.get(i)).map(l -> l.demande().name()).orElse("pas de réponse");
            if (lu.equals(MESSAGES.get(i + 1))) {
                justes++;
            } else {
                System.out.println("MESURE " + MESSAGES.get(i) + " -> " + lu);
            }
        }
        System.out.println("MESURE secrétaire : " + justes + " justes sur " + MESSAGES.size() / 2);
        assertTrue(justes >= MESSAGES.size() / 2 * 0.8);
    }
}
