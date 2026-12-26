package tn.esprit.dentalcare.odontogramme.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Fields read from Dossier Médical. Extra JSON fields are ignored. */
public final class AvisDossier {

    private AvisDossier() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Consentement(boolean autorise, String message) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Verdict(String niveau) {
    }

    public record Medicament(String medicament) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Protocole(Long id, String acteCode) {
    }

    public record OuvertureSuivi(String patientId, Long acteId, Long protocoleId, Long etapePlanId) {
    }
}
