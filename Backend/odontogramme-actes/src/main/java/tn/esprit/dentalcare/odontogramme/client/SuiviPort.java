package tn.esprit.dentalcare.odontogramme.client;

/** Opens a follow-up after an invasive act when Suivi has a matching protocol. */
public interface SuiviPort {

    void ouvrirApresActe(String patientId, Long acteId, Long etapePlanId, String typeActe);
}
