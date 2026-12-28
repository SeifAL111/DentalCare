package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.JournalAcces;
import tn.esprit.dentalcare.dossiermedical.domain.PorteePartage;

import java.time.LocalDateTime;

public record JournalAccesResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "1") Long partageId,
        @Schema(example = "praticien-moreau") String praticienId,
        @Schema(example = "2026-12-28T11:00:00") LocalDateTime accedeLe,
        @Schema(example = "192.0.2.10") String adresse,
        @Schema(example = "RESUME_MEDICAL") PorteePartage portee) {

    public static JournalAccesResponse from(JournalAcces j) {
        return new JournalAccesResponse(
                j.getId(),
                j.getPartageId(),
                j.getPraticienId(),
                j.getAccedeLe(),
                j.getAdresse(),
                j.getPortee());
    }
}
