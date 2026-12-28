package tn.esprit.dentalcare.suivi.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FacteursRisque(boolean protocoleRenforce) {
}
