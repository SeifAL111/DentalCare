package tn.esprit.dentalcare.plantraitement.dto;

import java.time.LocalDate;
import tn.esprit.dentalcare.plantraitement.domain.EtapePlan;
import tn.esprit.dentalcare.plantraitement.domain.StatutEtape;

public record EtapeResponse(
        Long id,
        Integer ordre,
        String acteCode,
        Integer dent,
        StatutEtape statut,
        LocalDate bloqueeJusquau
) {
    /** Délai de cicatrisation passé : l'étape est de nouveau planifiée, sans attendre d'événement. */
    public static EtapeResponse from(EtapePlan etape) {
        boolean attend = etape.attendCicatrisation();
        StatutEtape statut = etape.getStatut() == StatutEtape.EN_ATTENTE_CICATRISATION && !attend
                ? StatutEtape.PLANIFIEE : etape.getStatut();
        return new EtapeResponse(
                etape.getId(),
                etape.getOrdre(),
                etape.getActeCode(),
                etape.getDent(),
                statut,
                attend ? etape.getBloqueeJusquau() : null
        );
    }
}
