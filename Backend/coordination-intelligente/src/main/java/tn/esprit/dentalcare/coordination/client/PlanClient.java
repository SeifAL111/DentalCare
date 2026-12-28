package tn.esprit.dentalcare.coordination.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** Client OpenFeign vers plan-traitement : lire le catalogue, créer un brouillon. */
@FeignClient(name = "plan-traitement")
public interface PlanClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Acte(String code) {
    }

    record EtapeACreer(int ordre, String acteCode, Integer dent) {
    }

    record PlanACreer(String patientId, List<EtapeACreer> etapes) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PlanCree(Long id) {
    }

    @GetMapping("/api/actes-catalogue")
    List<Acte> catalogue();

    @PostMapping("/api/plans")
    PlanCree creer(@RequestBody PlanACreer plan);
}
