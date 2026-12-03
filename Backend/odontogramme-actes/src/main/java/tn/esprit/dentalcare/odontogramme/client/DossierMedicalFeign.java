package tn.esprit.dentalcare.odontogramme.client;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.odontogramme.service.BusinessRuleException;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class DossierMedicalFeign implements DossierMedicalPort {

    private static final Logger log = LoggerFactory.getLogger(DossierMedicalFeign.class);

    private final DossierMedicalClient client;

    public DossierMedicalFeign(DossierMedicalClient client) {
        this.client = client;
    }

    @Override
    public void verifierConsentement(String patientId, String typeActe) {
        try {
            AvisDossier.Consentement avis = client.consentement(patientId, typeActe);
            if (avis != null && !avis.autorise()) {
                throw new BusinessRuleException(avis.message() != null
                        ? avis.message()
                        : "Consentement manquant pour " + typeActe);
            }
        } catch (BusinessRuleException refus) {
            throw refus;
        } catch (FeignException.NotFound absent) {
            throw new BusinessRuleException("Aucun dossier médical pour le patient " + patientId);
        } catch (RuntimeException indisponible) {
            log.warn("Dossier médical injoignable, consentement non vérifié pour {} : {}",
                    patientId, indisponible.getMessage());
        }
    }

    @Override
    public void verifierMedicament(String patientId, String medicament) {
        try {
            AvisDossier.Verdict verdict = client.contreIndication(patientId, new AvisDossier.Medicament(medicament));
            if (verdict != null && "BLOQUANT".equals(verdict.niveau())) {
                throw new BusinessRuleException("Prescription refusée : " + medicament
                        + " est contre-indiqué pour le patient " + patientId);
            }
            if (verdict != null && "AVERTISSEMENT".equals(verdict.niveau())) {
                log.warn("Avertissement de prescription pour {} : {}", patientId, medicament);
            }
        } catch (BusinessRuleException refus) {
            throw refus;
        } catch (FeignException.NotFound absent) {
            throw new BusinessRuleException("Aucun dossier médical pour le patient " + patientId);
        } catch (RuntimeException indisponible) {
            log.warn("Dossier médical injoignable, médicament non vérifié pour {} : {}",
                    patientId, indisponible.getMessage());
        }
    }
}
