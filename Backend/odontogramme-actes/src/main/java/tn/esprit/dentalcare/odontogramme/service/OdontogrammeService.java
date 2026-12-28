package tn.esprit.dentalcare.odontogramme.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;
import tn.esprit.dentalcare.odontogramme.domain.EvenementDentaire;
import tn.esprit.dentalcare.odontogramme.domain.Fdi;
import tn.esprit.dentalcare.odontogramme.domain.TypeEvenement;
import tn.esprit.dentalcare.odontogramme.dto.CorrectionRequest;
import tn.esprit.dentalcare.odontogramme.dto.DentEtatResponse;
import tn.esprit.dentalcare.odontogramme.dto.EvenementResponse;
import tn.esprit.dentalcare.odontogramme.dto.HistoriqueDentResponse;
import tn.esprit.dentalcare.odontogramme.dto.OdontogrammeResponse;
import tn.esprit.dentalcare.odontogramme.repository.EvenementDentaireRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Reads the tooth history and rebuilds the state of the mouth from it.
 * Nothing here overwrites a past event: a correction is a new event.
 */
@Service
@Transactional(readOnly = true)
public class OdontogrammeService {

    private final EvenementDentaireRepository evenements;

    public OdontogrammeService(EvenementDentaireRepository evenements) {
        this.evenements = evenements;
    }

    /**
     * Rules 3 and 4: state of the 32 teeth, now (date empty) or at the end of a past day.
     * A patient with no event has 32 SAINE teeth: this service does not own patients.
     */
    public OdontogrammeResponse odontogramme(String patientId, LocalDate date) {
        LocalDateTime etatAu = date == null ? LocalDateTime.now() : date.atTime(LocalTime.MAX);
        List<EvenementDentaire> tous =
                evenements.findByPatientIdAndDateLessThanEqualOrderByDateAscIdAsc(patientId, etatAu);

        // groupingBy keeps the replay order inside each tooth's list
        Map<Integer, List<EvenementDentaire>> parDent =
                tous.stream().collect(Collectors.groupingBy(EvenementDentaire::getDent));

        List<DentEtatResponse> dents = new ArrayList<>();
        Map<EtatDent, Long> resume = new EnumMap<>(EtatDent.class);
        for (Integer dent : Fdi.TOUTES_LES_DENTS) {
            List<EvenementDentaire> historique = parDent.getOrDefault(dent, List.of());
            EtatDent etat = ReglesCliniques.rejouer(historique);
            LocalDateTime derniere = historique.isEmpty() ? null : historique.get(historique.size() - 1).getDate();
            dents.add(new DentEtatResponse(dent, etat, derniere));
            resume.merge(etat, 1L, Long::sum);
        }
        return new OdontogrammeResponse(patientId, etatAu, resume, dents);
    }

    /** History of one tooth, oldest first. Rule 1: invalid FDI number gives 400. */
    public HistoriqueDentResponse historique(String patientId, Integer dent) {
        ReglesCliniques.verifierDent(dent);
        List<EvenementDentaire> historique = evenements.findByPatientIdAndDentOrderByDateAscIdAsc(patientId, dent);
        return new HistoriqueDentResponse(patientId, dent, ReglesCliniques.rejouer(historique),
                historique.stream().map(EvenementResponse::from).toList());
    }

    /**
     * Corrects a mistake by appending a CORRECTION event that sets the right state.
     * The wrong event stays in the history, so every change remains traceable.
     */
    @Transactional
    public EvenementResponse corriger(String patientId, Integer dent, CorrectionRequest requete) {
        ReglesCliniques.verifierDent(dent);
        List<EvenementDentaire> historique = evenements.findByPatientIdAndDentOrderByDateAscIdAsc(patientId, dent);
        EtatDent etatActuel = ReglesCliniques.rejouer(historique);
        if (etatActuel == requete.etatCorrige()) {
            throw new BusinessRuleException("La dent " + dent + " est déjà " + etatActuel
                    + " : la correction ne change rien.");
        }
        String commentaire = "Correction par " + Signataire.de(requete.dentisteId()) + " (" + etatActuel + " -> "
                + requete.etatCorrige() + ") : " + requete.motif();
        EvenementDentaire correction = evenements.save(new EvenementDentaire(patientId, dent,
                TypeEvenement.CORRECTION, requete.etatCorrige(), LocalDateTime.now(), null, commentaire));
        return EvenementResponse.from(correction);
    }
}
