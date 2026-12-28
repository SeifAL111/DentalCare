package tn.esprit.dentalcare.odontogramme.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "dossier-medical")
public interface DossierMedicalClient {

    @GetMapping("/api/dossiers/patient/{patientId}/consentements/verifier")
    AvisDossier.Consentement consentement(@PathVariable("patientId") String patientId,
                                          @RequestParam("acte") String acte);

    @PostMapping("/api/dossiers/patient/{patientId}/contre-indications/verifier")
    AvisDossier.Verdict contreIndication(@PathVariable("patientId") String patientId,
                                         @RequestBody AvisDossier.Medicament medicament);
}
