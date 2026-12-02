package tn.esprit.dentalcare.odontogramme.domain;

/**
 * What happened to a tooth. Each event of the history has one of these types.
 * CORRECTION is used to fix a mistake: the wrong event stays in the history and a
 * new CORRECTION event sets the right state.
 */
public enum TypeEvenement {
    CARIE_DIAGNOSTIQUEE,
    OBTURATION,
    DEVITALISATION,
    EXTRACTION,
    POSE_IMPLANT,
    POSE_COURONNE,
    EMPREINTE,
    DETARTRAGE,
    CORRECTION
}
