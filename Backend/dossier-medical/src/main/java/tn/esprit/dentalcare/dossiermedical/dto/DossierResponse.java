package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.esprit.dentalcare.dossiermedical.domain.DossierMedical;
import tn.esprit.dentalcare.dossiermedical.domain.StatutAllergies;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record DossierResponse(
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
        @Schema(example = "0") Long version) {

    public static DossierResponse from(DossierMedical d) {
        return new DossierResponse(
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
                d.getVersion());
    }
}
