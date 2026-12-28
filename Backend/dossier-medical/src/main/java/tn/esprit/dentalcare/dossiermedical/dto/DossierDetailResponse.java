package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.DossierMedical;
import tn.esprit.dentalcare.dossiermedical.domain.StatutAllergies;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Vue complète d'un dossier, renvoyée par GET /api/dossiers/{id}.
 */
public record DossierDetailResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "2026-12-28") LocalDate creeLe,
        @Schema(example = "2026-12-28T10:15:00") LocalDateTime misAJourLe,
        @Schema(example = "RENSEIGNEES") StatutAllergies statutAllergies,
        @Schema(example = "A+") String groupeSanguin,
        @Schema(example = "Dr Hela Mansour") String medecinTraitant,
        @Schema(example = "Sami Karoui (conjoint)") String contactUrgenceNom,
        @Schema(example = "+216 22 123 456") String contactUrgenceTelephone,
        @Schema(example = "Patiente anxieuse, préfère les rendez-vous du matin.") String observations,
        @Schema(example = "0") Long version,
        List<AllergieResponse> allergies,
        List<AntecedentResponse> antecedents,
        List<ConsentementResponse> consentements) {

    public static DossierDetailResponse from(DossierMedical d,
                                             List<AllergieResponse> allergies,
                                             List<AntecedentResponse> antecedents,
                                             List<ConsentementResponse> consentements) {
        return new DossierDetailResponse(
                d.getId(),
                d.getPatientId(),
                d.getCreeLe(),
                d.getMisAJourLe(),
                d.getStatutAllergies(),
                d.getGroupeSanguin(),
                d.getMedecinTraitant(),
                d.getContactUrgenceNom(),
                d.getContactUrgenceTelephone(),
                d.getObservations(),
                d.getVersion(),
                allergies,
                antecedents,
                consentements);
    }
}
