package tn.esprit.dentalcare.dossiermedical.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonInclude;
import tn.esprit.dentalcare.dossiermedical.domain.PorteePartage;
import tn.esprit.dentalcare.dossiermedical.domain.StatutAllergies;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Ce que voit le destinataire d'un lien de partage. Les champs hors de la portée
 * sont laissés à null et n'apparaissent pas dans le JSON.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DossierPartageResponse(
        @Schema(example = "patient-ahmed") String patientId,
        @Schema(example = "RESUME_MEDICAL") PorteePartage portee,
        @Schema(example = "2026-12-29T10:15:00") LocalDateTime lienExpireLe,
        @Schema(example = "2") Integer consultationsRestantes,
        @Schema(example = "RENSEIGNEES") StatutAllergies statutAllergies,
        List<AllergieResponse> allergies,
        List<AntecedentResponse> antecedents,
        FacteursRisqueResponse facteursRisque,
        @Schema(example = "A+") String groupeSanguin,
        @Schema(example = "Sami Karoui (conjoint)") String contactUrgenceNom,
        @Schema(example = "+216 22 123 456") String contactUrgenceTelephone,
        List<ConsentementResponse> consentements) {
}
