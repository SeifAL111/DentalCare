package tn.esprit.dentalcare.odontogramme.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.odontogramme.domain.Ordonnance;
import tn.esprit.dentalcare.odontogramme.dto.LigneOrdonnanceDto;
import tn.esprit.dentalcare.odontogramme.dto.OrdonnanceRequest;
import tn.esprit.dentalcare.odontogramme.dto.OrdonnanceResponse;
import tn.esprit.dentalcare.odontogramme.repository.OrdonnanceRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class OrdonnanceService {

    private final OrdonnanceRepository ordonnances;

    public OrdonnanceService(OrdonnanceRepository ordonnances) {
        this.ordonnances = ordonnances;
    }

    @Transactional
    public OrdonnanceResponse creer(OrdonnanceRequest requete) {
        // TODO S6: before saving, ask Dossier Médical (OpenFeign) whether a medicine is contraindicated:
        //   POST /api/dossiers/patient/{patientId}/contre-indications/verifier
        //   BLOQUANT -> refuse with 409, AVERTISSEMENT -> save and return the warning.
        // TODO S8: reserve this operation to the DENTISTE role (Keycloak) and take dentisteId from the token.
        Ordonnance ordonnance = ordonnances.save(new Ordonnance(requete.patientId(), requete.dentisteId(),
                LocalDateTime.now(), requete.lignes().stream().map(LigneOrdonnanceDto::toEntity).toList()));
        return OrdonnanceResponse.from(ordonnance);
    }

    public OrdonnanceResponse lire(Long id) {
        return ordonnances.findById(id)
                .map(OrdonnanceResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Ordonnance " + id + " introuvable"));
    }

    public List<OrdonnanceResponse> parPatient(String patientId) {
        return ordonnances.findByPatientIdOrderByDateDescIdDesc(patientId).stream()
                .map(OrdonnanceResponse::from)
                .toList();
    }
}
