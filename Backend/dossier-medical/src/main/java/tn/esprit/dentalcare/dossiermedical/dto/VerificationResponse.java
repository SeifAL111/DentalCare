package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.FamilleMedicament;
import tn.esprit.dentalcare.dossiermedical.domain.NiveauContreIndication;
import tn.esprit.dentalcare.dossiermedical.service.RaisonContreIndication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Verdict renvoyé à l'Odontogramme (et plus tard à l'agent Clinique IA).
 * Le service appelant décide : BLOQUANT → il refuse l'ordonnance (422).
 */
public record VerificationResponse(
        @Schema(example = "1") Long dossierId,
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "Amoxicilline 1 g") String medicament,
        @Schema(example = "BLOQUANT") NiveauContreIndication niveau,
        @Schema(example = "[\"PENICILLINES\"]") Set<FamilleMedicament> famillesDetectees,
        List<RaisonContreIndication> raisons,
        @Schema(example = "true") boolean aValiderParPraticien,
        @Schema(example = "2026-12-28T10:15:00") LocalDateTime verifieLe) {
}
