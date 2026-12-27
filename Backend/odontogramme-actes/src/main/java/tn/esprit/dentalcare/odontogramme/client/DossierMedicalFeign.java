package tn.esprit.dentalcare.odontogramme.client;

import feign.FeignException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;
import tn.esprit.dentalcare.odontogramme.service.BusinessRuleException;
import tn.esprit.dentalcare.odontogramme.service.ServiceIndisponibleException;

@Component
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class DossierMedicalFeign implements DossierMedicalPort {

    private static final Logger log = LoggerFactory.getLogger(DossierMedicalFeign.class);

    private final DossierMedicalClient client;
    private final CircuitBreaker disjoncteur;

    public DossierMedicalFeign(DossierMedicalClient client, CircuitBreakerFactory<?, ?> disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.create("dossier-medical");
    }

    /** Appel protégé par le disjoncteur ; l'erreur d'origine (ex. 404) est rendue telle quelle à l'appelant. */
    private <T> T appeler(Supplier<T> appel) {
        return disjoncteur.run(appel, erreur -> {
            throw erreur instanceof RuntimeException origine ? origine : new IllegalStateException(erreur);
        });
    }

    @Override
    public void verifierConsentement(String patientId, String typeActe) {
        try {
            AvisDossier.Consentement avis = appeler(() -> client.consentement(patientId, typeActe));
            if (avis != null && !avis.autorise()) {
                throw new BusinessRuleException(avis.message() != null
                        ? avis.message()
                        : "Consentement manquant pour " + typeActe);
            }
        } catch (BusinessRuleException refus) {
            throw refus;
        } catch (FeignException.NotFound absent) {
            throw new BusinessRuleException("Aucun dossier médical pour le patient " + patientId);
        } catch (FeignException.Unauthorized | FeignException.Forbidden tokenRefuse) {
            // Ce n'est pas une panne : on n'enregistre pas un acte sans avoir pu lire le consentement
            throw new ServiceIndisponibleException("Acte refusé : le dossier médical n'a pas accepté le token, "
                    + "le consentement ne peut pas être vérifié. Reconnectez-vous.");
        } catch (RuntimeException indisponible) {
            log.warn("Dossier médical injoignable, consentement non vérifié pour {} : {}",
                    patientId, indisponible.getMessage());
        }
    }

    /** Sans réponse de Dossier Médical, les allergies sont inconnues : la prescription est refusée (503). */
    @Override
    public void verifierMedicament(String patientId, String medicament) {
        try {
            AvisDossier.Verdict verdict = appeler(
                    () -> client.contreIndication(patientId, new AvisDossier.Medicament(medicament)));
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
            log.warn("Dossier médical injoignable, prescription refusée pour {} : {}",
                    patientId, indisponible.getMessage());
            throw new ServiceIndisponibleException("Prescription refusée : dossier-medical est indisponible, "
                    + "les allergies ne peuvent pas être vérifiées. Réessayez plus tard.");
        }
    }
}
