package tn.esprit.dentalcare.suivi.client;

/** Asks Dossier Médical whether this patient needs the reinforced protocol. */
public interface RisquePatient {

    boolean protocoleRenforce(String patientId, String acteCode);
}
