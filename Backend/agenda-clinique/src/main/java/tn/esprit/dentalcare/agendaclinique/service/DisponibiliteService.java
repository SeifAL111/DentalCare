package tn.esprit.dentalcare.agendaclinique.service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.agendaclinique.domain.Disponibilite;
import tn.esprit.dentalcare.agendaclinique.dto.DisponibiliteDtos.DisponibiliteRequest;
import tn.esprit.dentalcare.agendaclinique.dto.DisponibiliteDtos.DisponibiliteResponse;
import tn.esprit.dentalcare.agendaclinique.repository.DisponibiliteRepository;
import tn.esprit.dentalcare.agendaclinique.web.ApiException;

@Service
@Transactional
public class DisponibiliteService {

    private final DisponibiliteRepository disponibiliteRepository;

    public DisponibiliteService(DisponibiliteRepository disponibiliteRepository) {
        this.disponibiliteRepository = disponibiliteRepository;
    }

    @Transactional(readOnly = true)
    public List<DisponibiliteResponse> lister(String praticienId) {
        List<Disponibilite> plages = (praticienId == null || praticienId.isBlank())
                ? disponibiliteRepository.findAllByOrderByPraticienIdAscJourAscDebutAsc()
                : disponibiliteRepository.findByPraticienIdOrderByJourAscDebutAsc(praticienId);
        return plages.stream().map(DisponibiliteResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DisponibiliteResponse get(Long id) {
        return DisponibiliteResponse.from(getEntity(id));
    }

    public DisponibiliteResponse creer(DisponibiliteRequest request) {
        return enregistrer(new Disponibilite(), request);
    }

    /** Les rendez-vous déjà confirmés ne bougent pas : la plage sert seulement aux prochaines réservations. */
    public DisponibiliteResponse modifier(Long id, DisponibiliteRequest request) {
        return enregistrer(getEntity(id), request);
    }

    public void supprimer(Long id) {
        disponibiliteRepository.delete(getEntity(id));
    }

    private DisponibiliteResponse enregistrer(Disponibilite d, DisponibiliteRequest request) {
        if (!request.debut().isBefore(request.fin())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "L'heure de début doit précéder l'heure de fin");
        }
        String praticienId = request.praticienId().trim();
        boolean chevauche = disponibiliteRepository.findByPraticienIdAndJour(praticienId, request.jour())
                .stream()
                .filter(p -> !p.getId().equals(d.getId())) // une plage ne se chevauche pas elle-même
                .anyMatch(p -> p.chevauche(request.debut(), request.fin()));
        if (chevauche) {
            throw new ApiException(HttpStatus.CONFLICT, "Cette plage chevauche une plage existante du praticien");
        }
        d.setPraticienId(praticienId);
        d.setJour(request.jour());
        d.setDebut(request.debut());
        d.setFin(request.fin());
        return DisponibiliteResponse.from(disponibiliteRepository.save(d));
    }

    private Disponibilite getEntity(Long id) {
        return disponibiliteRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Disponibilité introuvable : " + id));
    }
}
