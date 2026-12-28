package tn.esprit.dentalcare.odontogramme.service;

import tn.esprit.dentalcare.odontogramme.domain.EtatDent;
import tn.esprit.dentalcare.odontogramme.domain.EvenementDentaire;
import tn.esprit.dentalcare.odontogramme.domain.Fdi;
import tn.esprit.dentalcare.odontogramme.domain.TypeActe;
import tn.esprit.dentalcare.odontogramme.domain.TypeEvenement;

import java.util.List;

/**
 * The clinical rules of the service, as pure functions (no database), so they are
 * easy to test and to explain.
 *
 * | Act              | Refused when the tooth is      | Tooth state after |
 * |------------------|--------------------------------|-------------------|
 * | DIAGNOSTIC_CARIE | ABSENTE, IMPLANT               | CARIEE            |
 * | DETARTRAGE       | ABSENTE                        | unchanged         |
 * | SOIN_CARIE       | ABSENTE, IMPLANT, COURONNE     | OBTUREE           |
 * | DEVITALISATION   | ABSENTE, IMPLANT               | OBTUREE           |
 * | EXTRACTION       | ABSENTE, IMPLANT               | ABSENTE           |
 * | EMPREINTE        | ABSENTE                        | unchanged         |
 * | IMPLANT          | anything but ABSENTE           | IMPLANT           |
 * | POSE_COURONNE    | ABSENTE                        | COURONNE          |
 *
 * These rules are demo examples, to be validated by a dentist.
 */
public final class ReglesCliniques {

    private ReglesCliniques() {
    }

    /** Rule 1: FDI numbering, otherwise 400. */
    public static void verifierDent(Integer dent) {
        if (!Fdi.estValide(dent)) {
            throw new InvalidFieldException("dent",
                    dent + " n'est pas un numéro FDI valide (11-18, 21-28, 31-38 ou 41-48)");
        }
    }

    /**
     * Rule 3: the state of a tooth is the result of replaying its events in order.
     * The events must already be sorted by date then id. No event means SAINE.
     */
    public static EtatDent rejouer(List<EvenementDentaire> evenementsTries) {
        EtatDent etat = EtatDent.SAINE;
        for (EvenementDentaire evenement : evenementsTries) {
            etat = evenement.getEtatResultant();
        }
        return etat;
    }

    /** Rule 2: an act incompatible with the current state of the tooth is refused with 409. */
    public static void verifierCompatibilite(TypeActe acte, EtatDent etatActuel, int dent) {
        if (!estCompatible(acte, etatActuel)) {
            throw new BusinessRuleException("Acte " + acte + " impossible sur la dent " + dent
                    + " : son état actuel est " + etatActuel + ". " + raison(acte));
        }
    }

    public static boolean estCompatible(TypeActe acte, EtatDent etat) {
        return switch (acte) {
            case DIAGNOSTIC_CARIE, DEVITALISATION, EXTRACTION ->
                    etat != EtatDent.ABSENTE && etat != EtatDent.IMPLANT;
            case SOIN_CARIE -> etat != EtatDent.ABSENTE && etat != EtatDent.IMPLANT && etat != EtatDent.COURONNE;
            case DETARTRAGE, EMPREINTE, POSE_COURONNE -> etat != EtatDent.ABSENTE;
            case IMPLANT -> etat == EtatDent.ABSENTE;
        };
    }

    /** State of the tooth after the act. */
    public static EtatDent etatApres(TypeActe acte, EtatDent etatAvant) {
        return switch (acte) {
            case DIAGNOSTIC_CARIE -> EtatDent.CARIEE;
            case SOIN_CARIE, DEVITALISATION -> EtatDent.OBTUREE;
            case EXTRACTION -> EtatDent.ABSENTE;
            case IMPLANT -> EtatDent.IMPLANT;
            case POSE_COURONNE -> EtatDent.COURONNE;
            case DETARTRAGE, EMPREINTE -> etatAvant;
        };
    }

    /** Type of the event an act writes in the tooth history. */
    public static TypeEvenement typeEvenement(TypeActe acte) {
        return switch (acte) {
            case DIAGNOSTIC_CARIE -> TypeEvenement.CARIE_DIAGNOSTIQUEE;
            case DETARTRAGE -> TypeEvenement.DETARTRAGE;
            case SOIN_CARIE -> TypeEvenement.OBTURATION;
            case DEVITALISATION -> TypeEvenement.DEVITALISATION;
            case EXTRACTION -> TypeEvenement.EXTRACTION;
            case EMPREINTE -> TypeEvenement.EMPREINTE;
            case IMPLANT -> TypeEvenement.POSE_IMPLANT;
            case POSE_COURONNE -> TypeEvenement.POSE_COURONNE;
        };
    }

    private static String raison(TypeActe acte) {
        return switch (acte) {
            case IMPLANT -> "Un implant se pose seulement sur une dent absente.";
            case SOIN_CARIE -> "Un soin de carie se fait sur une dent naturelle présente, sans couronne.";
            case DIAGNOSTIC_CARIE, DEVITALISATION, EXTRACTION -> "Cet acte demande une dent naturelle présente.";
            case DETARTRAGE, EMPREINTE, POSE_COURONNE -> "Cet acte demande une dent présente.";
        };
    }
}
