package tn.esprit.dentalcare.odontogramme.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.odontogramme.client.DossierMedicalPort;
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
    private final DossierMedicalPort dossier;

    public OrdonnanceService(OrdonnanceRepository ordonnances, DossierMedicalPort dossier) {
        this.ordonnances = ordonnances;
        this.dossier = dossier;
    }

    @Transactional
    public OrdonnanceResponse creer(OrdonnanceRequest requete) {
        requete.lignes().forEach(ligne -> dossier.verifierMedicament(requete.patientId(), ligne.medicament()));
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
