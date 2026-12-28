package tn.esprit.dentalcare.suivi.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.dentalcare.suivi.dto.ProtocoleRequest;
import tn.esprit.dentalcare.suivi.dto.ProtocoleResponse;
import tn.esprit.dentalcare.suivi.dto.QuestionRequest;
import tn.esprit.dentalcare.suivi.dto.QuestionResponse;
import tn.esprit.dentalcare.suivi.entity.Protocole;
import tn.esprit.dentalcare.suivi.entity.QuestionSuivi;
import tn.esprit.dentalcare.suivi.exception.BadRequestException;
import tn.esprit.dentalcare.suivi.exception.ConflictException;
import tn.esprit.dentalcare.suivi.exception.ResourceNotFoundException;
import tn.esprit.dentalcare.suivi.repository.ProtocoleRepository;

import java.util.List;
import java.util.stream.Collectors;
import tn.esprit.dentalcare.suivi.repository.ReponsePatientRepository;
import tn.esprit.dentalcare.suivi.repository.SuiviRepository;

/**
 * Service gérant la création et la consultation des protocoles post-opératoires.
 */
@Service
@Transactional
public class ProtocoleService {

    private final ProtocoleRepository protocoleRepository;
    private final SuiviRepository suiviRepository;
    private final ReponsePatientRepository reponseRepository;

    public ProtocoleService(ProtocoleRepository protocoleRepository, SuiviRepository suiviRepository,
                            ReponsePatientRepository reponseRepository) {
        this.protocoleRepository = protocoleRepository;
        this.suiviRepository = suiviRepository;
        this.reponseRepository = reponseRepository;
    }

    public ProtocoleResponse createProtocole(ProtocoleRequest request) {
        if (protocoleRepository.existsByActeCode(request.getActeCode())) {
            throw new ConflictException("Un protocole existe déjà pour le code d'acte : " + request.getActeCode());
        }

        Protocole protocole = new Protocole(
                request.getActeCode(),
                request.getJours(),
                request.getConsignes()
        );

        if (request.getQuestions() != null) {
            request.getQuestions().forEach(qDto -> {
                QuestionSuivi question = new QuestionSuivi(qDto.getLibelle(), qDto.getSeuilAlerte());
                protocole.addQuestion(question);
            });
        }

        Protocole saved = protocoleRepository.save(protocole);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ProtocoleResponse> getAllProtocoles() {
        return protocoleRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProtocoleResponse getProtocoleById(Long id) {
        Protocole protocole = protocoleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Protocole introuvable avec l'identifiant : " + id));
        return mapToResponse(protocole);
    }

    /** Une question déjà répondue garde son identifiant : les réponses des patients ne sont jamais perdues. */
    public ProtocoleResponse updateProtocole(Long id, ProtocoleRequest request) {
        Protocole protocole = trouver(id);
        if (!protocole.getActeCode().equals(request.getActeCode())) {
            if (suiviRepository.existsByProtocoleId(id)) {
                throw new ConflictException("Des suivis utilisent ce protocole : son acte ne peut plus changer");
            }
            if (protocoleRepository.existsByActeCode(request.getActeCode())) {
                throw new ConflictException("Un protocole existe déjà pour le code d'acte : " + request.getActeCode());
            }
        }
        protocole.setActeCode(request.getActeCode());
        protocole.setJours(new ArrayList<>(request.getJours()));
        protocole.setConsignes(request.getConsignes());
        remplacerQuestions(protocole, request.getQuestions());
        return mapToResponse(protocoleRepository.saveAndFlush(protocole));
    }

    private void remplacerQuestions(Protocole protocole, List<QuestionRequest> demandees) {
        Map<String, Integer> seuils = new LinkedHashMap<>();
        for (QuestionRequest q : demandees) {
            if (seuils.putIfAbsent(q.getLibelle(), q.getSeuilAlerte()) != null) {
                throw new BadRequestException("Deux questions ont le même libellé : " + q.getLibelle());
            }
        }
        for (QuestionSuivi question : List.copyOf(protocole.getQuestions())) {
            Integer seuil = seuils.remove(question.getLibelle());
            if (seuil != null) {
                question.setSeuilAlerte(seuil);
            } else if (reponseRepository.existsByQuestionId(question.getId())) {
                throw new ConflictException("Un patient a déjà répondu à cette question, elle ne peut pas être retirée : "
                        + question.getLibelle());
            } else {
                protocole.getQuestions().remove(question); // orphanRemoval : la ligne est supprimée
            }
        }
        seuils.forEach((libelle, seuil) -> protocole.addQuestion(new QuestionSuivi(libelle, seuil)));
    }

    public void deleteProtocole(Long id) {
        Protocole protocole = trouver(id);
        if (suiviRepository.existsByProtocoleId(id)) {
            throw new ConflictException("Des suivis utilisent le protocole " + protocole.getActeCode()
                    + " : il ne peut pas être supprimé");
        }
        protocoleRepository.delete(protocole);
    }

    private Protocole trouver(Long id) {
        return protocoleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Protocole introuvable avec l'identifiant : " + id));
    }

    public ProtocoleResponse mapToResponse(Protocole protocole) {
        List<QuestionResponse> questionResponses = protocole.getQuestions().stream()
                .map(q -> new QuestionResponse(q.getId(), q.getLibelle(), q.getSeuilAlerte()))
                .collect(Collectors.toList());

        return new ProtocoleResponse(
                protocole.getId(),
                protocole.getActeCode(),
                protocole.getJours(),
                protocole.getConsignes(),
                questionResponses
        );
    }
}
