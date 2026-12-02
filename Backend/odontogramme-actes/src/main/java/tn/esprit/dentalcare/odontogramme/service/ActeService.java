package tn.esprit.dentalcare.odontogramme.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.odontogramme.domain.Acte;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;
import tn.esprit.dentalcare.odontogramme.domain.EvenementDentaire;
import tn.esprit.dentalcare.odontogramme.dto.ActeRequest;
import tn.esprit.dentalcare.odontogramme.dto.ActeResponse;
import tn.esprit.dentalcare.odontogramme.repository.ActeRepository;
import tn.esprit.dentalcare.odontogramme.repository.EvenementDentaireRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Records clinical acts. Each act writes one event in the tooth history,
 * in the same transaction: either both are saved or neither is.
 */
@Service
@Transactional(readOnly = true)
public class ActeService {

    private final ActeRepository actes;
    private final EvenementDentaireRepository evenements;

    public ActeService(ActeRepository actes, EvenementDentaireRepository evenements) {
        this.actes = actes;
        this.evenements = evenements;
    }

    @Transactional
    public ActeResponse creer(ActeRequest requete) {
        // Rule 1: FDI numbering (400)
        ReglesCliniques.verifierDent(requete.dent());

        LocalDateTime date = requete.date() != null ? requete.date() : LocalDateTime.now();
        List<EvenementDentaire> historique =
                evenements.findByPatientIdAndDentOrderByDateAscIdAsc(requete.patientId(), requete.dent());

        // Append-only: a new act cannot be placed before the last event of the tooth,
        // otherwise it would change the meaning of history that is already recorded.
        if (!historique.isEmpty()) {
            LocalDateTime dernier = historique.get(historique.size() - 1).getDate();
            if (date.isBefore(dernier)) {
                throw new BusinessRuleException("La date de l'acte (" + date + ") est antérieure au dernier "
                        + "événement de la dent " + requete.dent() + " (" + dernier + "). "
                        + "L'historique ne se réécrit pas : utilisez une correction.");
            }
        }

        // Rule 3 then rule 2: rebuild the current state, then check the act is compatible (409)
        EtatDent etatAvant = ReglesCliniques.rejouer(historique);
        ReglesCliniques.verifierCompatibilite(requete.typeActe(), etatAvant, requete.dent());

        // TODO S6: for an invasive act, ask Dossier Médical (OpenFeign) whether a valid consent exists:
        //   GET /api/dossiers/patient/{patientId}/consentements/verifier?acte={typeActe}

        // Rule 5: the plan step is stored as an ID only, no call to Plan de Traitement
        Acte acte = actes.save(new Acte(requete.patientId(), requete.dentisteId(), requete.dent(),
                requete.typeActe(), date, requete.etapePlanId(), requete.notes()));

        EvenementDentaire evenement = evenements.save(new EvenementDentaire(requete.patientId(), requete.dent(),
                ReglesCliniques.typeEvenement(requete.typeActe()),
                ReglesCliniques.etatApres(requete.typeActe(), etatAvant),
                date, acte.getId(), "Acte n°" + acte.getId() + " : " + requete.typeActe()));

        // TODO S7: publish ActeRealise on RabbitMQ (consumed by Plan de Traitement and Suivi Post-opératoire)

        return ActeResponse.from(acte, evenement);
    }

    public ActeResponse lire(Long id) {
        Acte acte = actes.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Acte " + id + " introuvable"));
        EvenementDentaire evenement = evenements.findByActeIdOrderByDateAscIdAsc(id).stream()
                .findFirst().orElse(null);
        return ActeResponse.from(acte, evenement);
    }

    /** Acts of a patient, most recent first, each with its event (2 queries in total). */
    public List<ActeResponse> parPatient(String patientId) {
        Map<Long, EvenementDentaire> evenementParActe = evenements.findByPatientIdOrderByDateAscIdAsc(patientId)
                .stream()
                .filter(e -> e.getActeId() != null)
                .collect(Collectors.toMap(EvenementDentaire::getActeId, Function.identity(), (a, b) -> a));
        return actes.findByPatientIdOrderByDateDescIdDesc(patientId).stream()
                .map(a -> ActeResponse.from(a, evenementParActe.get(a.getId())))
                .toList();
    }
}
