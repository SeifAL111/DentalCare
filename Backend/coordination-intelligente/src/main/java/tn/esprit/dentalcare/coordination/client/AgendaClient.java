package tn.esprit.dentalcare.coordination.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/** Client OpenFeign : l'adresse de l'agenda est donnée par Eureka, à partir de son nom. */
@FeignClient(name = "agenda-clinique")
public interface AgendaClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Rdv(Long id, String acteCode, LocalDateTime debut, String praticienId, String statut, Long etapePlanId) {
    }

    record Deplacement(LocalDateTime nouveauDebut, Long fauteuilId) {
    }

    @GetMapping("/api/rdv")
    List<Rdv> rendezVous(@RequestParam("patientId") String patientId);

    @GetMapping("/api/creneaux")
    List<AgendaPort.Creneau> creneaux(@RequestParam("acte") String acte, @RequestParam("praticien") String praticien,
                                      @RequestParam("date") String date, @RequestParam("jours") int jours);

    @PatchMapping("/api/rdv/{id}/deplacer")
    void deplacer(@PathVariable("id") Long id, @RequestBody Deplacement deplacement);
}
