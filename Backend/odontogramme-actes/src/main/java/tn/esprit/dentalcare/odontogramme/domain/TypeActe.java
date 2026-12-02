package tn.esprit.dentalcare.odontogramme.domain;

/**
 * Clinical act a dentist performs on one tooth.
 *
 * The codes are shared vocabulary with the other services (they never read our
 * database, they only use the same names):
 * - Dossier Médical TypeActe: DETARTRAGE, SOIN_CARIE, DEVITALISATION, EXTRACTION,
 *   IMPLANT, POSE_COURONNE (used for the consent check in S6).
 * - Plan de Traitement ActeCatalogue codes: DETARTRAGE, EMPREINTE, EXTRACTION,
 *   POSE_COURONNE (and DEVIT, which the team still has to align with DEVITALISATION).
 * DIAGNOSTIC_CARIE exists only here: it records that a tooth is decayed.
 *
 * The mapping act -> event type -> resulting tooth state is a business rule
 * and lives in the service layer.
 */
public enum TypeActe {
    DIAGNOSTIC_CARIE,
    DETARTRAGE,
    SOIN_CARIE,
    DEVITALISATION,
    EXTRACTION,
    EMPREINTE,
    IMPLANT,
    POSE_COURONNE
}
