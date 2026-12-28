package tn.esprit.dentalcare.odontogramme.client;

/** Questions Odontogramme asks Dossier Médical before it records an act or a prescription. */
public interface DossierMedicalPort {

    void verifierConsentement(String patientId, String typeActe);

    void verifierMedicament(String patientId, String medicament);
}
