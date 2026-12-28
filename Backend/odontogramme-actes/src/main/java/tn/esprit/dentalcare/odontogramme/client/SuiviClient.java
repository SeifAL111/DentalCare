package tn.esprit.dentalcare.odontogramme.client;

import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "suivi-postoperatoire")
public interface SuiviClient {

    @GetMapping("/api/protocoles")
    List<AvisDossier.Protocole> protocoles();

    @PostMapping("/api/suivis")
    void ouvrir(@RequestBody AvisDossier.OuvertureSuivi ouverture);
}
