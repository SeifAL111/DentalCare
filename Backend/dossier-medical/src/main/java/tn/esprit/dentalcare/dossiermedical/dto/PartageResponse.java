package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.PartageTemporaire;
import tn.esprit.dentalcare.dossiermedical.domain.PorteePartage;

import java.time.LocalDateTime;

public record PartageResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "exemple-de-jeton-de-partage") String token,
        @Schema(example = "/api/dossiers/partages/exemple-de-jeton-de-partage") String lien,
        @Schema(example = "praticien-moreau") String praticienId,
        @Schema(example = "RESUME_MEDICAL") PorteePartage portee,
        @Schema(example = "Avis du parodontiste avant greffe gingivale") String motif,
        @Schema(example = "2026-12-28T10:15:00") LocalDateTime creeLe,
        @Schema(example = "2026-12-29T10:15:00") LocalDateTime expireLe,
        @Schema(example = "1") int nbConsultations,
        @Schema(example = "3") Integer nbConsultationsMax,
        @Schema(example = "false") boolean revoque,
        @Schema(example = "true") boolean utilisable) {

    /** Chemin relatif, servi derrière la Gateway sous /api/dossiers/**. */
    public static final String CHEMIN_CONSULTATION = "/api/dossiers/partages/";

    public static PartageResponse from(PartageTemporaire p) {
        return new PartageResponse(
                p.getId(),
                p.getToken(),
                CHEMIN_CONSULTATION + p.getToken(),
                p.getPraticienId(),
                p.getPortee(),
                p.getMotif(),
                p.getCreeLe(),
                p.getExpireLe(),
                p.getNbConsultations(),
                p.getNbConsultationsMax(),
                p.isRevoque(),
                p.estUtilisable(LocalDateTime.now()));
    }
}
