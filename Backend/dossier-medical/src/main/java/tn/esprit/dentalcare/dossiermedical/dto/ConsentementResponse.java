package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.Consentement;
import tn.esprit.dentalcare.dossiermedical.domain.StatutConsentement;
import tn.esprit.dentalcare.dossiermedical.domain.TypeActe;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ConsentementResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "1") Long dossierId,
        @Schema(example = "IMPLANT") TypeActe typeActe,
        @Schema(example = "Nadia Karoui") String signataire,
        @Schema(example = "praticien-moreau") String praticienId,
        @Schema(example = "v1") String versionDocument,
        @Schema(example = "J'ai été informée du déroulement de la pose d'implant, des risques et des alternatives.") String texteInforme,
        @Schema(example = "2026-12-28T10:15:00") LocalDateTime signeLe,
        @Schema(example = "2027-12-28") LocalDate expireLe,
        @Schema(example = "SIGNE") StatutConsentement statut,
        @Schema(example = "2027-01-05T09:00:00") LocalDateTime revoqueLe,
        @Schema(example = "Le patient souhaite réfléchir à une alternative") String motifRevocation,
        @Schema(example = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08") String empreinte) {

    public static ConsentementResponse from(Consentement c) {
        return new ConsentementResponse(
                c.getId(),
                c.getDossier().getId(),
                c.getTypeActe(),
                c.getSignataire(),
                c.getPraticienId(),
                c.getVersionDocument(),
                c.getTexteInforme(),
                c.getSigneLe(),
                c.getExpireLe(),
                c.statutAu(LocalDate.now()),
                c.getRevoqueLe(),
                c.getMotifRevocation(),
                c.getEmpreinte());
    }
}
