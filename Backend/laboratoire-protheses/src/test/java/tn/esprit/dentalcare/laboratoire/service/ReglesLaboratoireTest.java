package tn.esprit.dentalcare.laboratoire.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.domain.StatutProthese;
import tn.esprit.dentalcare.laboratoire.messaging.RetardJob;
import tn.esprit.dentalcare.laboratoire.repository.CommandeProtheseRepository;

/** La machine à états des commandes, les retouches, et l'annonce d'un retard quand le service tourne en deux exemplaires. */
@SpringBootTest
@DirtiesContext
class ReglesLaboratoireTest {

    @Autowired
    private CommandeProtheseService service;

    @Autowired
    private CommandeProtheseRepository commandes;

    @Autowired
    private RetardJob retardJob;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private Long commande(StatutProthese statut, LocalDate promesse) {
        Long labo = service.listerLaboratoires().get(0).getId();
        CommandeProthese c = service.creerCommande(CommandeProthese.builder().patientId("patient-test")
                .typeProthese("Couronne").datePromesse(promesse).build(), labo);
        c.setStatut(statut);
        return commandes.save(c).getId();
    }

    /** Pour chaque statut : ceux où l'on peut aller. Tout autre changement est refusé. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "EN_ATTENTE     | ACCEPTEE,ANNULEE",
        "ACCEPTEE       | EN_FABRICATION,ANNULEE",
        "EN_FABRICATION | CONTROLE",
        "CONTROLE       | PRETE,RETOUCHE",
        "PRETE          | LIVREE",
        "LIVREE         | POSEE,RETOUCHE",
        "POSEE          | RETOUCHE",
        "RETOUCHE       | EN_FABRICATION",
        "ANNULEE        | ''"
    })
    void seulesLesTransitionsPrevuesSontAcceptees(StatutProthese depart, String prevues) {
        Set<StatutProthese> permises = EnumSet.noneOf(StatutProthese.class);
        for (String s : prevues.isBlank() ? new String[0] : prevues.split(",")) {
            permises.add(StatutProthese.valueOf(s.trim()));
        }
        for (StatutProthese cible : StatutProthese.values()) {
            Long id = commande(depart, null);
            if (permises.contains(cible)) {
                assertEquals(cible, service.changerStatut(id, cible).getStatut());
            } else {
                assertThrows(IllegalStateException.class, () -> service.changerStatut(id, cible), depart + " vers " + cible);
                assertEquals(depart, service.trouverParId(id).getStatut());
            }
        }
    }

    /** Une retouche suit la même machine à états : la prothèse doit déjà exister. */
    @ParameterizedTest
    @CsvSource({"EN_ATTENTE,false", "ACCEPTEE,false", "EN_FABRICATION,false", "CONTROLE,true", "PRETE,false",
        "LIVREE,true", "POSEE,true", "RETOUCHE,false", "ANNULEE,false"})
    void uneRetoucheEstPossibleSeulementApresLaFabrication(StatutProthese statut, boolean possible) {
        Long id = commande(statut, null);
        if (possible) {
            assertNotNull(service.ajouterRetouche(id, "Occlusion trop haute").getId());
            assertEquals(StatutProthese.RETOUCHE, service.trouverParId(id).getStatut());
        } else {
            assertThrows(IllegalStateException.class, () -> service.ajouterRetouche(id, "Occlusion trop haute"));
            assertEquals(statut, service.trouverParId(id).getStatut());
        }
    }

    /** Kubernetes lance deux exemplaires : les deux vérifient les retards en même temps, un seul message part. */
    @Test
    void deuxExemplairesAnnoncentUnRetardUneSeuleFois() throws Exception {
        retardJob.verifierRetards(); // retards des données de démo
        clearInvocations(rabbitTemplate);
        commande(StatutProthese.EN_FABRICATION, LocalDate.now().minusDays(1));
        doAnswer(appel -> {
            Thread.sleep(400); // RabbitMQ lent : les deux exemplaires sont en même temps au même endroit
            return null;
        }).when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));

        ExecutorService exemplaires = Executors.newFixedThreadPool(2);
        List<Future<Integer>> resultats = List.of(
                exemplaires.submit(retardJob::verifierRetards), exemplaires.submit(retardJob::verifierRetards));
        int annonces = resultats.get(0).get() + resultats.get(1).get();
        exemplaires.shutdown();

        assertEquals(1, annonces);
        verify(rabbitTemplate, times(1)).convertAndSend(eq("dentalcare.labo.events"), eq("prothese.en.retard"), any(Object.class));
    }
}
