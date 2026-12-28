package tn.esprit.dentalcare.plantraitement.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Client OpenFeign : l'adresse de l'odontogramme est donnée par Eureka, à partir de son nom. */
@FeignClient(name = "odontogramme-actes")
public interface OdontogrammeClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Odontogramme(List<Dent> dents) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Dent(Integer dent, String etat) {
    }

    @GetMapping("/api/odontogrammes/{patientId}")
    Odontogramme etatActuel(@PathVariable("patientId") String patientId);
}
