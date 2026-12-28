package tn.esprit.dentalcare.plantraitement.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.plantraitement.client.OdontogrammePort;
import tn.esprit.dentalcare.plantraitement.domain.ActeCatalogue;
import tn.esprit.dentalcare.plantraitement.domain.Devis;
import tn.esprit.dentalcare.plantraitement.domain.Echeance;
import tn.esprit.dentalcare.plantraitement.domain.EtapePlan;
import tn.esprit.dentalcare.plantraitement.domain.Facture;
import tn.esprit.dentalcare.plantraitement.domain.OrigineAccord;
import tn.esprit.dentalcare.plantraitement.domain.PlanTraitement;
import tn.esprit.dentalcare.plantraitement.domain.StatutEtape;
import tn.esprit.dentalcare.plantraitement.domain.StatutPlan;
import tn.esprit.dentalcare.plantraitement.dto.CreatePlanRequest;
import tn.esprit.dentalcare.plantraitement.dto.DevisResponse;
import tn.esprit.dentalcare.plantraitement.dto.EcheanceResponse;
import tn.esprit.dentalcare.plantraitement.dto.EtapeRequest;
import tn.esprit.dentalcare.plantraitement.dto.EtapeResponse;
import tn.esprit.dentalcare.plantraitement.dto.FactureResponse;
import tn.esprit.dentalcare.plantraitement.dto.PlanResponse;
import tn.esprit.dentalcare.plantraitement.dto.UpdatePlanRequest;
import tn.esprit.dentalcare.plantraitement.messaging.PlanEvent;
import tn.esprit.dentalcare.plantraitement.repository.EtapePlanRepository;
import tn.esprit.dentalcare.plantraitement.repository.FactureRepository;
import tn.esprit.dentalcare.plantraitement.repository.PlanTraitementRepository;
import tn.esprit.dentalcare.plantraitement.web.ApiException;

@Service
@Transactional
public class PlanTraitementService {

    /** Actes suivis d'une vraie cicatrisation (le délai du catalogue sert aussi, par exemple, au laboratoire). */
    private static final Set<String> ACTES_AVEC_CICATRISATION = Set.of("DEVIT", "EXTRACTION");

    /** Actes impossibles sur une dent absente. */
    private static final Set<String> ACTES_SUR_DENT_PRESENTE =
            Set.of("DEVIT", "SOIN_CARIE", "EXTRACTION", "EMPREINTE", "POSE_COURONNE");

    private final PlanTraitementRepository planRepository;
    private final EtapePlanRepository etapePlanRepository;
    private final ActeCatalogueService catalogueService;
    private final FactureRepository factureRepository;
    private final ApplicationEventPublisher events;
    private final OdontogrammePort odontogramme;

    public PlanTraitementService(
            PlanTraitementRepository planRepository,
            EtapePlanRepository etapePlanRepository,
            ActeCatalogueService catalogueService,
            FactureRepository factureRepository,
            ApplicationEventPublisher events,
            OdontogrammePort odontogramme) {
        this.planRepository = planRepository;
        this.etapePlanRepository = etapePlanRepository;
        this.catalogueService = catalogueService;
        this.factureRepository = factureRepository;
        this.events = events;
        this.odontogramme = odontogramme;
    }

    public PlanResponse create(CreatePlanRequest request) {
        List<EtapeRequest> etapes = request.etapes() == null ? List.of() : request.etapes();
        validateEtapes(etapes);

        PlanTraitement plan = new PlanTraitement();
        plan.setPatientId(request.patientId());
        plan.setStatut(StatutPlan.BROUILLON);

        for (EtapeRequest etapeRequest : sortedEtapes(etapes)) {
            ActeCatalogue acte = catalogueService.getEntity(etapeRequest.acteCode());
            EtapePlan etape = new EtapePlan();
            etape.setOrdre(etapeRequest.ordre());
            etape.setActeCode(acte.getCode());
            etape.setDent(etapeRequest.dent());
            etape.setStatut(StatutEtape.PLANIFIEE);
            plan.addEtape(etape);
        }
        verifierDents(plan.getPatientId(), plan.getEtapes());

        recalculateFinancials(plan);
        return PlanResponse.from(planRepository.save(plan));
    }

    @Transactional(readOnly = true)
    public PlanResponse getById(Long id) {
        return PlanResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<PlanResponse> findByPatient(String patientId) {
        return planRepository.findByPatientIdOrderByCreeLeDesc(patientId).stream()
                .map(PlanResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PlanResponse> findAll() {
        return planRepository.findAll().stream().map(PlanResponse::from).toList();
    }

    public PlanResponse update(Long id, UpdatePlanRequest request) {
        PlanTraitement plan = getEntity(id);
        ensureEditable(plan);
        plan.setPatientId(request.patientId());
        plan.setMisAJourLe(LocalDateTime.now());
        return PlanResponse.from(planRepository.save(plan));
    }

    @Transactional(readOnly = true)
    public List<EtapeResponse> listEtapes(Long planId) {
        getEntity(planId);
        return etapePlanRepository.findByPlan_IdOrderByOrdreAsc(planId).stream()
                .map(EtapeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EtapeResponse getEtape(Long planId, Long etapeId) {
        getEntity(planId);
        return EtapeResponse.from(getEtapeByPlan(planId, etapeId));
    }

    public EtapeResponse addEtape(Long planId, EtapeRequest request) {
        PlanTraitement plan = getEntity(planId);
        ensureEditable(plan);
        validateSingleEtape(request, plan, null);

        ActeCatalogue acte = catalogueService.getEntity(request.acteCode());
        EtapePlan etape = new EtapePlan();
        etape.setPlan(plan);
        etape.setOrdre(request.ordre());
        etape.setActeCode(acte.getCode());
        etape.setDent(request.dent());
        etape.setStatut(StatutEtape.PLANIFIEE);
        verifierDents(plan.getPatientId(), List.of(etape));
        EtapePlan saved = etapePlanRepository.saveAndFlush(etape);

        // keep in-memory collection consistent
        plan.getEtapes().add(saved);
        recalculateFinancials(plan);
        plan.setMisAJourLe(LocalDateTime.now());
        planRepository.save(plan);
        return EtapeResponse.from(saved);
    }

    public EtapeResponse updateEtape(Long planId, Long etapeId, EtapeRequest request) {
        PlanTraitement plan = getEntity(planId);
        ensureEditable(plan);
        EtapePlan etape = getEtapeByPlan(planId, etapeId);
        validateSingleEtape(request, plan, etapeId);

        ActeCatalogue acte = catalogueService.getEntity(request.acteCode());
        etape.setOrdre(request.ordre());
        etape.setActeCode(acte.getCode());
        etape.setDent(request.dent());
        verifierDents(plan.getPatientId(), List.of(etape));
        EtapePlan saved = etapePlanRepository.saveAndFlush(etape);

        recalculateFinancials(plan);
        plan.setMisAJourLe(LocalDateTime.now());
        planRepository.save(plan);
        return EtapeResponse.from(saved);
    }

    public void deleteEtape(Long planId, Long etapeId) {
        PlanTraitement plan = getEntity(planId);
        ensureEditable(plan);
        EtapePlan etape = getEtapeByPlan(planId, etapeId);
        plan.getEtapes().removeIf(e -> e.getId().equals(etapeId));
        etapePlanRepository.delete(etape);
        etapePlanRepository.flush();

        recalculateFinancials(plan);
        plan.setMisAJourLe(LocalDateTime.now());
        planRepository.save(plan);
    }

    public PlanResponse proposer(Long id) {
        PlanTraitement plan = getEntity(id);
        if (plan.getStatut() != StatutPlan.BROUILLON) {
            throw new ApiException(HttpStatus.CONFLICT, "Only BROUILLON plans can be proposed");
        }
        if (plan.getEtapes().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot propose a plan without steps");
        }
        verifierDents(plan.getPatientId(), plan.getEtapes());
        plan.setStatut(StatutPlan.PROPOSE);
        plan.setMisAJourLe(LocalDateTime.now());
        return PlanResponse.from(planRepository.save(plan));
    }

    /**
     * Le patient a donné son accord à la clinique : {@code membre} est la personne de l'équipe qui l'enregistre.
     * {@code reserverSeances} demande aussi les séances ; si l'agenda refuse, l'acceptation est annulée (Saga).
     */
    public PlanResponse accepter(Long id, boolean reserverSeances, String membre) {
        return accepter(getEntity(id), reserverSeances, OrigineAccord.CLINIQUE, membre);
    }

    /** Le patient accepte lui-même, et seulement son plan : {@code patient} est le nom de son compte. */
    public PlanResponse accepterParLePatient(Long id, String patient) {
        PlanTraitement plan = getEntity(id);
        if (!plan.getPatientId().equals(patient)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Ce plan est celui d'un autre patient");
        }
        return accepter(plan, false, OrigineAccord.PATIENT, patient);
    }

    /**
     * Accept quotation: the plan is frozen, then Agenda and Laboratoire are told by RabbitMQ (Saga).
     * If one of them refuses, {@link #refuserParLaboratoire} or {@link #refuserParAgenda} cancels the acceptance.
     */
    private PlanResponse accepter(PlanTraitement plan, boolean reserverSeances, OrigineAccord accord, String acceptePar) {
        if (plan.getStatut() != StatutPlan.PROPOSE) {
            throw new ApiException(HttpStatus.CONFLICT, "Only PROPOSE plans can be accepted");
        }
        plan.setStatut(StatutPlan.ACCEPTE);
        plan.setMotifRefusLabo(null);
        plan.setMotifRefusAgenda(null);
        plan.setSeancesApresAccord(false);
        plan.setMisAJourLe(LocalDateTime.now());
        if (plan.getDevis() != null) {
            plan.getDevis().accepter(accord, acceptePar);
        }
        PlanTraitement saved = planRepository.save(plan);
        annoncerPlanAccepte(saved, reserverSeances);
        return PlanResponse.from(saved);
    }

    /**
     * Le plan est accepté : l'équipe demande toutes les séances à l'agenda. Le même événement est envoyé de nouveau ;
     * l'agenda garde les rendez-vous déjà pris et le laboratoire ne commande rien en double.
     */
    public PlanResponse reserverSeances(Long id) {
        PlanTraitement plan = getEntity(id);
        if (plan.getStatut() != StatutPlan.ACCEPTE) {
            throw new ApiException(HttpStatus.CONFLICT, "Only ACCEPTE plans can be booked");
        }
        plan.setMotifRefusAgenda(null);
        plan.setSeancesApresAccord(true);
        plan.setMisAJourLe(LocalDateTime.now());
        PlanTraitement saved = planRepository.save(plan);
        annoncerPlanAccepte(saved, true);
        return PlanResponse.from(saved);
    }

    /** Chapitre 7 : annonce asynchrone « plan accepté » (envoyée à RabbitMQ après le commit). */
    private void annoncerPlanAccepte(PlanTraitement saved, boolean reserverSeances) {
        events.publishEvent(new PlanEvent(
                PlanEvent.PLAN_ACCEPTE,
                saved.getId(),
                saved.getPatientId(),
                saved.getStatut().name(),
                null,
                null,
                null,
                saved.getEtapes().stream().map(EtapePlan::getActeCode).toList(),
                LocalDateTime.now(),
                saved.getEtapes().stream()
                        .map(e -> new PlanEvent.EtapePlanifiee(e.getId(), e.getActeCode(), e.getDent(),
                                catalogueService.getEntity(e.getActeCode()).getDelaiCicatrisationJours()))
                        .toList(),
                null,
                reserverSeances));
    }

    public PlanResponse demarrer(Long id) {
        PlanTraitement plan = getEntity(id);
        if (plan.getStatut() != StatutPlan.ACCEPTE) {
            throw new ApiException(HttpStatus.CONFLICT, "Only ACCEPTE plans can start");
        }
        plan.setStatut(StatutPlan.EN_COURS);
        plan.setMisAJourLe(LocalDateTime.now());
        return PlanResponse.from(planRepository.save(plan));
    }

    public PlanResponse abandonner(Long id) {
        PlanTraitement plan = getEntity(id);
        if (plan.getStatut() == StatutPlan.TERMINE) {
            throw new ApiException(HttpStatus.CONFLICT, "Finished plans cannot be abandoned");
        }
        plan.setStatut(StatutPlan.ABANDONNE);
        plan.setMisAJourLe(LocalDateTime.now());
        PlanTraitement saved = planRepository.save(plan);
        // Chapitre 7 : annonce asynchrone « plan abandonné » (l'agenda ne propose plus ses actes)
        events.publishEvent(new PlanEvent(
                PlanEvent.PLAN_ABANDONNE,
                saved.getId(),
                saved.getPatientId(),
                saved.getStatut().name(),
                null,
                null,
                null,
                null,
                LocalDateTime.now(),
                null,
                null,
                null));
        return PlanResponse.from(saved);
    }

    /**
     * Compensation de la Saga : le laboratoire a refusé la commande. Si aucun soin n'a commencé, le plan
     * revient à PROPOSE et l'agenda est prévenu. Sinon le plan continue : on garde seulement le motif.
     */
    public boolean refuserParLaboratoire(Long planId, String motif) {
        return annulerAcceptation(planId, plan -> plan.setMotifRefusLabo(motif));
    }

    /**
     * Même compensation quand l'agenda n'a pas pu réserver les séances demandées avec l'acceptation. Si elles ont été
     * demandées après, l'accord du patient reste valable : on garde seulement le motif.
     */
    public boolean refuserParAgenda(Long planId, String motif) {
        PlanTraitement accepte = planRepository.findById(planId)
                .filter(plan -> plan.getStatut() == StatutPlan.ACCEPTE && plan.isSeancesApresAccord()).orElse(null);
        if (accepte != null) {
            accepte.setMotifRefusAgenda(motif);
            accepte.setMisAJourLe(LocalDateTime.now());
            return false;
        }
        return annulerAcceptation(planId, plan -> plan.setMotifRefusAgenda(motif));
    }

    private boolean annulerAcceptation(Long planId, Consumer<PlanTraitement> noterLeMotif) {
        PlanTraitement plan = planRepository.findById(planId).orElse(null);
        if (plan == null || (plan.getStatut() != StatutPlan.ACCEPTE && plan.getStatut() != StatutPlan.EN_COURS)) {
            return false; // plan inconnu, abandonné, ou message déjà traité
        }
        noterLeMotif.accept(plan);
        plan.setMisAJourLe(LocalDateTime.now());
        if (plan.getStatut() == StatutPlan.EN_COURS) {
            return false;
        }
        plan.setStatut(StatutPlan.PROPOSE);
        if (plan.getDevis() != null) {
            plan.getDevis().annulerAccord();
        }
        events.publishEvent(new PlanEvent(
                PlanEvent.ACCEPTATION_ANNULEE,
                plan.getId(),
                plan.getPatientId(),
                plan.getStatut().name(),
                null,
                null,
                null,
                null,
                LocalDateTime.now(),
                null,
                null,
                null));
        return true;
    }

    public FactureResponse realiserEtape(Long planId, Long etapeId) {
        return realiserEtape(planId, etapeId, null);
    }

    /** L'acte vient de l'odontogramme : il doit correspondre à l'étape, puis les règles habituelles s'appliquent. */
    public FactureResponse realiserDepuisActe(Long etapeId, String patientId, String typeActe, Long acteId) {
        EtapePlan etape = etapePlanRepository.findById(etapeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Step not found: " + etapeId));
        PlanTraitement plan = etape.getPlan();
        if (!plan.getPatientId().equals(patientId)) {
            throw new ApiException(HttpStatus.CONFLICT, "L'étape appartient à un autre patient");
        }
        String acteCode = "DEVITALISATION".equals(typeActe) ? "DEVIT" : typeActe; // même acte, deux codes
        if (!etape.getActeCode().equals(acteCode)) {
            throw new ApiException(HttpStatus.CONFLICT, "L'étape prévoit " + etape.getActeCode() + ", pas " + typeActe);
        }
        return realiserEtape(plan.getId(), etapeId, acteId);
    }

    private FactureResponse realiserEtape(Long planId, Long etapeId, Long acteId) {
        PlanTraitement plan = getEntity(planId);
        if (plan.getStatut() != StatutPlan.EN_COURS && plan.getStatut() != StatutPlan.ACCEPTE) {
            throw new ApiException(HttpStatus.CONFLICT, "Plan must be ACCEPTE or EN_COURS");
        }
        if (plan.getStatut() == StatutPlan.ACCEPTE) {
            plan.setStatut(StatutPlan.EN_COURS);
        }

        EtapePlan etape = plan.getEtapes().stream()
                .filter(e -> e.getId().equals(etapeId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Step not found: " + etapeId));

        if (etape.getStatut() == StatutEtape.REALISEE) {
            throw new ApiException(HttpStatus.CONFLICT, "Step already completed");
        }

        // Enforce order: previous steps must be completed
        boolean previousDone = plan.getEtapes().stream()
                .filter(e -> e.getOrdre() < etape.getOrdre())
                .allMatch(e -> e.getStatut() == StatutEtape.REALISEE);
        if (!previousDone) {
            throw new ApiException(HttpStatus.CONFLICT, "Previous steps must be completed first");
        }

        if (etape.attendCicatrisation()) {
            throw new ApiException(HttpStatus.CONFLICT, "En attente de cicatrisation de la dent " + etape.getDent()
                    + " jusqu'au " + etape.getBloqueeJusquau() + ", ou jusqu'à la clôture du suivi");
        }

        ActeCatalogue acte = catalogueService.getEntity(etape.getActeCode());
        etape.setStatut(StatutEtape.REALISEE);
        if (ACTES_AVEC_CICATRISATION.contains(acte.getCode())) {
            etapeSuivanteMemeDent(etape).ifPresent(suivante ->
                    suivante.bloquerJusquau(LocalDate.now().plusDays(acte.getDelaiCicatrisationJours())));
        }

        Facture facture = new Facture();
        facture.setPlanId(plan.getId());
        facture.setEtapeId(etape.getId());
        facture.setMontant(acte.getTarif());
        Facture saved = factureRepository.save(facture);

        boolean allDone = plan.getEtapes().stream().allMatch(e -> e.getStatut() == StatutEtape.REALISEE);
        if (allDone) {
            plan.setStatut(StatutPlan.TERMINE);
        }
        plan.setMisAJourLe(LocalDateTime.now());
        planRepository.save(plan);

        // Chapitre 7 : annonce asynchrone « étape réalisée » (suivi-postoperatoire ouvre un suivi)
        events.publishEvent(new PlanEvent(
                PlanEvent.ETAPE_REALISEE,
                plan.getId(),
                plan.getPatientId(),
                plan.getStatut().name(),
                etape.getId(),
                etape.getActeCode(),
                etape.getDent(),
                null,
                LocalDateTime.now(),
                null,
                acteId,
                null));

        return FactureResponse.from(saved);
    }

    /** Le suivi de cette étape est clôturé : l'étape suivante sur la même dent est débloquée. */
    public boolean confirmerCicatrisation(Long etapeId) {
        Optional<EtapePlan> enAttente = etapePlanRepository.findById(etapeId)
                .flatMap(this::etapeSuivanteMemeDent)
                .filter(e -> e.getStatut() == StatutEtape.EN_ATTENTE_CICATRISATION);
        enAttente.ifPresent(EtapePlan::debloquer);
        return enAttente.isPresent();
    }

    /** PATCH /api/plans/{id}/etapes/{etapeId}/debloquer : le dentiste décide sans attendre. */
    public EtapeResponse debloquer(Long planId, Long etapeId) {
        EtapePlan etape = getEtapeByPlan(planId, etapeId);
        if (etape.getStatut() != StatutEtape.EN_ATTENTE_CICATRISATION) {
            throw new ApiException(HttpStatus.CONFLICT, "Cette étape n'attend pas de cicatrisation");
        }
        etape.debloquer();
        return EtapeResponse.from(etape);
    }

    /** Première étape restante après celle-ci, sur la même dent. Sans numéro de dent, rien n'attend. */
    private Optional<EtapePlan> etapeSuivanteMemeDent(EtapePlan etape) {
        return etape.getPlan().getEtapes().stream()
                .filter(e -> etape.getDent() != null && etape.getDent().equals(e.getDent()))
                .filter(e -> e.getOrdre() > etape.getOrdre() && e.getStatut() != StatutEtape.REALISEE)
                .min(Comparator.comparing(EtapePlan::getOrdre));
    }

    @Transactional(readOnly = true)
    public DevisResponse getDevis(Long planId) {
        PlanTraitement plan = getEntity(planId);
        if (plan.getDevis() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No quotation for plan " + planId);
        }
        return DevisResponse.from(plan.getDevis());
    }

    @Transactional(readOnly = true)
    public List<EcheanceResponse> getEcheancier(Long planId) {
        PlanTraitement plan = getEntity(planId);
        return plan.getEcheances().stream().map(EcheanceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<FactureResponse> getFactures(Long planId) {
        getEntity(planId);
        return factureRepository.findByPlanIdOrderByEmiseLeDesc(planId).stream()
                .map(FactureResponse::from)
                .toList();
    }

    public void delete(Long id) {
        PlanTraitement plan = getEntity(id);
        if (plan.getStatut() != StatutPlan.BROUILLON) {
            throw new ApiException(HttpStatus.CONFLICT, "Only BROUILLON plans can be deleted");
        }
        planRepository.delete(plan);
    }

    private PlanTraitement getEntity(Long id) {
        return planRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Plan not found: " + id));
    }

    private EtapePlan getEtapeByPlan(Long planId, Long etapeId) {
        return etapePlanRepository.findByIdAndPlan_Id(etapeId, planId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Step not found: " + etapeId));
    }

    private EtapePlan getEtapeEntity(PlanTraitement plan, Long etapeId) {
        return getEtapeByPlan(plan.getId(), etapeId);
    }

    private void ensureEditable(PlanTraitement plan) {
        if (plan.getStatut() != StatutPlan.BROUILLON) {
            throw new ApiException(HttpStatus.CONFLICT, "Only BROUILLON plans can be modified");
        }
    }

    private void validateEtapes(List<EtapeRequest> etapes) {
        Set<Integer> ordres = new HashSet<>();
        for (EtapeRequest etape : etapes) {
            if (!ordres.add(etape.ordre())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Duplicate step order: " + etape.ordre());
            }
            catalogueService.getEntity(etape.acteCode());
            validateDent(etape.dent());
        }
    }

    private void validateSingleEtape(EtapeRequest request, PlanTraitement plan, Long currentEtapeId) {
        catalogueService.getEntity(request.acteCode());
        validateDent(request.dent());
        boolean duplicateOrdre = plan.getEtapes().stream()
                .filter(e -> currentEtapeId == null || !e.getId().equals(currentEtapeId))
                .anyMatch(e -> e.getOrdre().equals(request.ordre()));
        if (duplicateOrdre) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Duplicate step order: " + request.ordre());
        }
    }

    /**
     * Demande l'état actuel des dents à odontogramme-actes (OpenFeign) et refuse un acte sur une dent absente.
     * Si le service ne répond pas, la liste est vide : le plan continue sans ce contrôle.
     */
    private void verifierDents(String patientId, List<EtapePlan> etapes) {
        List<EtapePlan> aVerifier = etapes.stream()
                .filter(e -> e.getDent() != null && ACTES_SUR_DENT_PRESENTE.contains(e.getActeCode()))
                .toList();
        if (aVerifier.isEmpty()) {
            return; // rien à demander
        }
        Set<Integer> absentes = odontogramme.dentsAbsentes(patientId);
        for (EtapePlan etape : aVerifier) {
            if (absentes.contains(etape.getDent())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        etape.getActeCode() + " impossible : la dent " + etape.getDent() + " est absente");
            }
        }
    }

    private void validateDent(Integer dent) {
        if (dent != null && (dent < 11 || dent > 48)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid FDI tooth number: " + dent);
        }
    }

    private List<EtapeRequest> sortedEtapes(List<EtapeRequest> etapes) {
        return etapes.stream().sorted(Comparator.comparing(EtapeRequest::ordre)).toList();
    }

    private void recalculateFinancials(PlanTraitement plan) {
        BigDecimal total = BigDecimal.ZERO;
        for (EtapePlan etape : plan.getEtapes()) {
            total = total.add(catalogueService.getEntity(etape.getActeCode()).getTarif());
        }

        if (plan.getDevis() == null) {
            Devis devis = new Devis();
            devis.setPlan(plan);
            plan.setDevis(devis);
        }
        plan.getDevis().setMontantTotal(total);
        plan.getDevis().annulerAccord();

        plan.getEcheances().clear();
        buildEcheancier(plan, total);
    }

    private void buildEcheancier(PlanTraitement plan, BigDecimal total) {
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        BigDecimal half = total.divide(BigDecimal.valueOf(2), 3, RoundingMode.HALF_UP);
        BigDecimal rest = total.subtract(half);

        Echeance first = new Echeance();
        first.setMontant(half);
        first.setDateLimite(LocalDate.now().plusDays(7));
        first.setReglee(false);
        plan.addEcheance(first);

        Echeance second = new Echeance();
        second.setMontant(rest);
        second.setDateLimite(LocalDate.now().plusDays(30));
        second.setReglee(false);
        plan.addEcheance(second);
    }
}
