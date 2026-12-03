package tn.esprit.dentalcare.coordination.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.coordination.domain.StatutProposition;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionRequest;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.PropositionResponse;
import tn.esprit.dentalcare.coordination.service.PropositionService;

import java.util.List;

@RestController
@RequestMapping("/api/propositions")
@RequiredArgsConstructor
public class PropositionController {

    private final PropositionService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PropositionResponse creer(@Valid @RequestBody PropositionRequest request) {
        return service.creer(request);
    }

    @GetMapping
    public List<PropositionResponse> lister(@RequestParam(required = false) StatutProposition statut) {
        return service.lister(statut);
    }

    @GetMapping("/{id}")
    public PropositionResponse trouver(@PathVariable Long id) {
        return service.trouver(id);
    }

    @PatchMapping("/{id}/approuver")
    public PropositionResponse approuver(@PathVariable Long id,
                                         @RequestParam(defaultValue = "praticien-moreau") String decidePar) {
        return service.decider(id, StatutProposition.APPROUVEE, decidePar);
    }

    @PatchMapping("/{id}/rejeter")
    public PropositionResponse rejeter(@PathVariable Long id,
                                       @RequestParam(defaultValue = "praticien-moreau") String decidePar) {
        return service.decider(id, StatutProposition.REJETEE, decidePar);
    }
}
