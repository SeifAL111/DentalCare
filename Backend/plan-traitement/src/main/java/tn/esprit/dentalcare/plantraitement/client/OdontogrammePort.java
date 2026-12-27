package tn.esprit.dentalcare.plantraitement.client;

import java.util.Set;

/** Ce que le plan demande à l'odontogramme. */
public interface OdontogrammePort {

    /** Numéros des dents absentes du patient ; vide si l'odontogramme ne répond pas. */
    Set<Integer> dentsAbsentes(String patientId);
}
