package tn.esprit.dentalcare.suivi.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "dossier-medical")
public interface DossierMedicalClient {

    @GetMapping("/api/dossiers/patient/{patientId}/facteurs-risque")
    FacteursRisque facteurs(@PathVariable("patientId") String patientId,
                            @RequestParam(name = "acte", required = false) String acte);
}
