package tn.esprit.dentalcare.coordination.service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import tn.esprit.dentalcare.coordination.client.PlanPort;
import tn.esprit.dentalcare.coordination.client.PlanPort.Etape;
import tn.esprit.dentalcare.coordination.domain.OrigineProposition;
import tn.esprit.dentalcare.coordination.domain.Proposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.ia.AgentClinique;
import tn.esprit.dentalcare.coordination.web.NoteIncompriseException;

/** La note du dentiste devient une proposition de plan. Le plan est créé seulement après son approbation. */
@Service
public class NoteCliniqueService {

    private final AgentClinique agent;
    private final PlanPort plans;
    private final PropositionService propositions;

    public NoteCliniqueService(AgentClinique agent, PlanPort plans, PropositionService propositions) {
        this.agent = agent;
        this.plans = plans;
        this.propositions = propositions;
    }

    public PropositionResponse proposerUnPlan(String patientId, String note) {
        Set<String> catalogue = plans.actesDuCatalogue();
        List<Etape> etapes = agent.lire(note)
                .filter(plan -> plan.stream().allMatch(e -> catalogue.contains(e.acteCode())))
                .orElseThrow(NoteIncompriseException::new);
        String liste = IntStream.range(0, etapes.size())
                .mapToObj(i -> (i + 1) + ". " + etapes.get(i).acteCode() + (etapes.get(i).dent() == null ? "" : " dent " + etapes.get(i).dent()))
                .collect(Collectors.joining(", "));
        return propositions.proposer(Proposition.builder()
                .patientId(patientId).serviceCible("PLAN").origine(OrigineProposition.IA)
                .titre("Créer ce plan de traitement")
                .description("Note du dentiste : « " + note + " » Plan lu : " + liste + ".")
                .raison("Actes et dents lus dans la note. Vérifiez chaque ligne avant d'approuver.")
                .etapesPlan(ecrire(etapes))
                .build());
    }

    /** Une ligne simple en base : « DETARTRAGE,DEVIT:46 ». */
    static String ecrire(List<Etape> etapes) {
        return etapes.stream().map(e -> e.dent() == null ? e.acteCode() : e.acteCode() + ":" + e.dent())
                .collect(Collectors.joining(","));
    }

    static List<Etape> relire(String etapesPlan) {
        return List.of(etapesPlan.split(",")).stream().map(e -> e.split(":"))
                .map(e -> new Etape(e[0], e.length == 1 ? null : Integer.valueOf(e[1]))).toList();
    }
}
