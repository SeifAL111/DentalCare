package tn.esprit.dentalcare.agendaclinique.catalogue;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "plan-traitement")
public interface PlanCatalogueClient {

    @GetMapping("/api/actes-catalogue/{code}")
    DureeActe parCode(@PathVariable("code") String code);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DureeActe(String code, Integer dureeMinutes) {
    }
}
