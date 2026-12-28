package tn.esprit.dentalcare.odontogramme.domain;

/**
 * State of one tooth. It is never stored on its own: it is rebuilt by replaying
 * the events of the tooth. A tooth with no event is SAINE.
 */
public enum EtatDent {
    SAINE,
    CARIEE,
    OBTUREE,
    ABSENTE,
    IMPLANT,
    COURONNE
}
