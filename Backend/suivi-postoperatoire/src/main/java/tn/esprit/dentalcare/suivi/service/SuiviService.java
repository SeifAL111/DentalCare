package tn.esprit.dentalcare.suivi.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.suivi.client.RisquePatient;
import tn.esprit.dentalcare.suivi.dto.ConsignesResponse;
import tn.esprit.dentalcare.suivi.dto.SuiviRequest;
import tn.esprit.dentalcare.suivi.dto.SuiviResponse;
import tn.esprit.dentalcare.suivi.entity.Protocole;
import tn.esprit.dentalcare.suivi.entity.StatutSuivi;
import tn.esprit.dentalcare.suivi.entity.Suivi;
import tn.esprit.dentalcare.suivi.exception.ConflictException;
import tn.esprit.dentalcare.suivi.exception.ResourceNotFoundException;
import tn.esprit.dentalcare.suivi.messaging.SuiviEvent;
import tn.esprit.dentalcare.suivi.repository.ProtocoleRepository;
import tn.esprit.dentalcare.suivi.repository.ReponsePatientRepository;
import tn.esprit.dentalcare.suivi.repository.SuiviRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service gérant le cycle de vie du suivi post-opératoire :
 * ouverture, consultation, consignes, prise en charge et clôture.
 */
@Service
@Transactional
public class SuiviService {

    private final SuiviRepository suiviRepository;
    private final ProtocoleRepository protocoleRepository;
    private final RisquePatient risquePatient;
    private final ReponsePatientRepository reponseRepository;
    private final ApplicationEventPublisher events;

    /** Codes du catalogue de plan-traitement → code du protocole de suivi correspondant. */
    private static final Map<String, String> ALIAS = Map.of("DEVIT", "DEVITALISATION");

    public SuiviService(SuiviRepository suiviRepository, ProtocoleRepository protocoleRepository,
                        RisquePatient risquePatient, ReponsePatientRepository reponseRepository,
                        ApplicationEventPublisher events) {
        this.reponseRepository = reponseRepository;
        this.events = events;
        this.suiviRepository = suiviRepository;
        this.protocoleRepository = protocoleRepository;
        this.risquePatient = risquePatient;
    }

    public SuiviResponse openSuivi(SuiviRequest request) {
        Protocole protocole = protocoleRepository.findById(request.getProtocoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Protocole introuvable avec l'identifiant : " + request.getProtocoleId()));

        if (request.getEtapePlanId() != null) {
            Optional<Suivi> existant = suiviDeLActe(request.getPatientId(), request.getActeId(), request.getEtapePlanId());
            if (existant.isPresent()) {
                return mapToResponse(existant.get()); // l'étape avait déjà été marquée réalisée dans le plan
            }
        }
        return mapToResponse(creer(request.getPatientId(), request.getActeId(), request.getEtapePlanId(), protocole));
    }

    /**
     * Ouverture par événement : renvoie false si l'acte n'a pas de protocole, ou si son suivi existe déjà
     * (message livré deux fois, ou acte annoncé à la fois par l'odontogramme et par le plan).
     */
    public boolean ouvrirUneFois(String patientId, String acteCode, Long acteId, Long etapePlanId) {
        Optional<Protocole> protocole = protocoleRepository.findByActeCode(ALIAS.getOrDefault(acteCode, acteCode));
        if (protocole.isEmpty() || suiviDeLActe(patientId, acteId, etapePlanId).isPresent()) {
            return false;
        }
        creer(patientId, acteId, etapePlanId, protocole.get());
        return true;
    }

    /** Cherche par l'acte, puis par l'étape, et complète le numéro que le suivi ne connaissait pas encore. */
    private Optional<Suivi> suiviDeLActe(String patientId, Long acteId, Long etapePlanId) {
        Optional<Suivi> suivi = acteId == null ? Optional.empty()
                : suiviRepository.findFirstByPatientIdAndActeId(patientId, acteId);
        if (suivi.isEmpty() && etapePlanId != null) {
            suivi = suiviRepository.findFirstByEtapePlanId(etapePlanId);
        }
        suivi.ifPresent(s -> {
            s.setActeId(s.getActeId() == null ? acteId : s.getActeId());
            s.setEtapePlanId(s.getEtapePlanId() == null ? etapePlanId : s.getEtapePlanId());
        });
        return suivi;
    }

    private Suivi creer(String patientId, Long acteId, Long etapePlanId, Protocole protocole) {
        Suivi suivi = new Suivi(patientId, acteId, protocole);
        suivi.setEtapePlanId(etapePlanId);
        if (risquePatient.protocoleRenforce(patientId, protocole.getActeCode())) {
            suivi.setRenforce(true);
        }
        return suiviRepository.save(suivi);
    }

    /**
     * Le jour d'un contrôle (J+1, J+3) et le lendemain, le patient d'un suivi ACTIF qui n'a pas encore répondu
     * reçoit un rappel, une seule fois par contrôle. Le message part de Coordination, qui lit l'événement.
     * Appelée par SansReponseJob et par POST /api/suivis/envoyer-rappels.
     */
    public List<SuiviResponse> envoyerRappels(Long suiviId, LocalDate date) {
        List<SuiviResponse> rappeles = new ArrayList<>();
        for (Suivi suivi : suiviRepository.findByStatut(StatutSuivi.ACTIF)) {
            if (suiviId != null && !suiviId.equals(suivi.getId())) {
                continue;
            }
            LocalDate ouverture = suivi.getDateOuverture().toLocalDate();
            // Plus tard, ce n'est plus un rappel : verifierReponses signale le patient à la clinique
            Optional<Integer> jour = suivi.getProtocole().getJours().stream()
                    .filter(j -> !date.isBefore(ouverture.plusDays(j)) && !date.isAfter(ouverture.plusDays(j + 1L)))
                    .max(Integer::compare);
            if (jour.isEmpty() || dejaRappele(suivi, jour.get())
                    || reponseRepository.existsBySuiviIdAndJour(suivi.getId(), jour.get())) {
                continue;
            }
            suivi.setDernierRappelJour(jour.get());
            events.publishEvent(SuiviEvent.de(SuiviEvent.CONTROLE_PREVU, suivi, jour.get(), "Contrôle J+" + jour.get()));
            rappeles.add(mapToResponse(suivi));
        }
        return rappeles;
    }

    private static boolean dejaRappele(Suivi suivi, int jour) {
        return suivi.getDernierRappelJour() != null && suivi.getDernierRappelJour() >= jour;
    }

    /**
     * Un suivi ACTIF dont un jour de contrôle est dépassé de plus d'un jour, sans réponse, passe à
     * SANS_REPONSE et le patient est signalé une seule fois. Appelée par SansReponseJob et par
     * POST /api/suivis/verifier-reponses. Seul le dernier contrôle dépassé compte.
     */
    public List<SuiviResponse> verifierReponses(Long suiviId, LocalDate date) {
        List<SuiviResponse> signales = new ArrayList<>();
        for (Suivi suivi : suiviRepository.findByStatut(StatutSuivi.ACTIF)) {
            if (suiviId != null && !suiviId.equals(suivi.getId())) {
                continue;
            }
            LocalDate ouverture = suivi.getDateOuverture().toLocalDate();
            Optional<Integer> jour = suivi.getProtocole().getJours().stream()
                    .filter(j -> date.isAfter(ouverture.plusDays(j + 1L)))
                    .max(Integer::compare);
            if (jour.isPresent() && !reponseRepository.existsBySuiviIdAndJour(suivi.getId(), jour.get())) {
                suivi.setStatut(StatutSuivi.SANS_REPONSE);
                events.publishEvent(SuiviEvent.de(SuiviEvent.PATIENT_SANS_REPONSE, suivi, jour.get(),
                        "Aucune réponse au contrôle J+" + jour.get()));
                signales.add(mapToResponse(suivi));
            }
        }
        return signales;
    }

    @Transactional(readOnly = true)
    public List<SuiviResponse> getSuivisByPatient(String patientId) {
        List<Suivi> suivis = suiviRepository.findByPatientId(patientId);
        if (suivis.isEmpty()) {
            throw new ResourceNotFoundException("Aucun suivi trouvé pour le patient : " + patientId);
        }
        return suivis.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ConsignesResponse getConsignes(Long suiviId) {
        Suivi suivi = suiviRepository.findById(suiviId)
                .orElseThrow(() -> new ResourceNotFoundException("Suivi introuvable avec l'identifiant : " + suiviId));

        return new ConsignesResponse(
                suivi.getId(),
                suivi.getProtocole().getActeCode(),
                suivi.getProtocole().getConsignes()
        );
    }

    @Transactional(readOnly = true)
    public List<SuiviResponse> getSuivisEnAlerte() {
        return suiviRepository.findByStatut(StatutSuivi.EN_ALERTE).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<SuiviResponse> lister() {
        return suiviRepository.findAllByOrderByIdDesc().stream().map(this::mapToResponse).toList();
    }

    public SuiviResponse prendreEnCharge(Long suiviId) {
        Suivi suivi = suiviRepository.findById(suiviId)
                .orElseThrow(() -> new ResourceNotFoundException("Suivi introuvable avec l'identifiant : " + suiviId));

        if (suivi.getStatut() != StatutSuivi.EN_ALERTE) {
            throw new ConflictException("Impossible de prendre en charge ce suivi. Seul un suivi au statut EN_ALERTE peut être pris en charge (statut actuel : " + suivi.getStatut() + ")");
        }

        suivi.setStatut(StatutSuivi.PRIS_EN_CHARGE);
        Suivi updated = suiviRepository.save(suivi);
        return mapToResponse(updated);
    }

    public SuiviResponse cloturer(Long suiviId) {
        // TODO Keycloak rôle DENTISTE (S8) : Seul un utilisateur avec le rôle dentiste pourra clôturer
        Suivi suivi = suiviRepository.findById(suiviId)
                .orElseThrow(() -> new ResourceNotFoundException("Suivi introuvable avec l'identifiant : " + suiviId));

        if (suivi.getStatut() == StatutSuivi.CLOTURE) {
            throw new ConflictException("Le suivi avec l'identifiant " + suiviId + " est déjà clôturé.");
        }

        suivi.setStatut(StatutSuivi.CLOTURE);
        Suivi updated = suiviRepository.save(suivi);
        // Envoyé à RabbitMQ après le commit : le plan débloque l'étape suivante sur cette dent
        events.publishEvent(SuiviEvent.de(SuiviEvent.CICATRISATION_CONFIRMEE, updated, null, null));
        return mapToResponse(updated);
    }

    @Transactional(readOnly = true)
    public SuiviResponse getSuiviById(Long suiviId) {
        Suivi suivi = suiviRepository.findById(suiviId)
                .orElseThrow(() -> new ResourceNotFoundException("Suivi introuvable avec l'identifiant : " + suiviId));
        return mapToResponse(suivi);
    }

    public void deleteSuivi(Long suiviId) {
        Suivi suivi = suiviRepository.findById(suiviId)
                .orElseThrow(() -> new ResourceNotFoundException("Suivi introuvable avec l'identifiant : " + suiviId));
        suiviRepository.delete(suivi);
    }

    public SuiviResponse mapToResponse(Suivi suivi) {
        return new SuiviResponse(
                suivi.getId(),
                suivi.getPatientId(),
                suivi.getActeId(),
                suivi.isRenforce(),
                suivi.getStatut(),
                suivi.getProtocole().getId(),
                suivi.getProtocole().getActeCode(),
                suivi.getDateOuverture(),
                suivi.getEtapePlanId()
        );
    }
}
