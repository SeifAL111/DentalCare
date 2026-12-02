package tn.esprit.dentalcare.odontogramme.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tn.esprit.dentalcare.odontogramme.domain.EtatDent;
import tn.esprit.dentalcare.odontogramme.domain.EvenementDentaire;
import tn.esprit.dentalcare.odontogramme.domain.Fdi;
import tn.esprit.dentalcare.odontogramme.domain.TypeActe;
import tn.esprit.dentalcare.odontogramme.domain.TypeEvenement;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Unit tests of the clinical rules: no Spring, no database. */
class ReglesCliniquesTest {

    // ---- Rule 1: FDI numbering ----

    @ParameterizedTest
    @ValueSource(ints = {11, 14, 18, 21, 28, 31, 36, 38, 41, 46, 48})
    void dentFdiValide(int dent) {
        assertThat(Fdi.estValide(dent)).isTrue();
        assertThatCode(() -> ReglesCliniques.verifierDent(dent)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 9, 10, 19, 20, 29, 30, 39, 40, 49, 50, 51, 55, 100, -11})
    void dentFdiInvalide(int dent) {
        assertThat(Fdi.estValide(dent)).isFalse();
        assertThatThrownBy(() -> ReglesCliniques.verifierDent(dent))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessageContaining("FDI");
    }

    @Test
    void dentNulleInvalide() {
        assertThat(Fdi.estValide(null)).isFalse();
    }

    @Test
    void trenteDeuxDents() {
        assertThat(Fdi.TOUTES_LES_DENTS).hasSize(32).startsWith(11).endsWith(48).doesNotContain(19, 20, 29);
    }

    // ---- Rule 3: state rebuilt from events ----

    @Test
    void dentSansEvenementEstSaine() {
        assertThat(ReglesCliniques.rejouer(List.of())).isEqualTo(EtatDent.SAINE);
    }

    @Test
    void etatEstLeResultatDuRejeu() {
        List<EvenementDentaire> historique = List.of(
                evenement(TypeEvenement.CARIE_DIAGNOSTIQUEE, EtatDent.CARIEE, "2026-09-10T09:00:00"),
                evenement(TypeEvenement.OBTURATION, EtatDent.OBTUREE, "2026-09-24T10:00:00"),
                evenement(TypeEvenement.EXTRACTION, EtatDent.ABSENTE, "2026-10-05T11:00:00"));

        assertThat(ReglesCliniques.rejouer(historique)).isEqualTo(EtatDent.ABSENTE);
        // rule 4: state at a date = replay of the events up to that date
        assertThat(ReglesCliniques.rejouer(historique.subList(0, 1))).isEqualTo(EtatDent.CARIEE);
        assertThat(ReglesCliniques.rejouer(historique.subList(0, 2))).isEqualTo(EtatDent.OBTUREE);
    }

    // ---- Rule 2: compatibility of an act with the tooth state (409) ----

    @ParameterizedTest(name = "{0} sur une dent {1} -> 409")
    @CsvSource({
            "SOIN_CARIE, ABSENTE",
            "DEVITALISATION, ABSENTE",
            "POSE_COURONNE, ABSENTE",
            "EXTRACTION, ABSENTE",
            "IMPLANT, SAINE",
            "IMPLANT, IMPLANT",
            "SOIN_CARIE, IMPLANT",
            "SOIN_CARIE, COURONNE",
            "DIAGNOSTIC_CARIE, ABSENTE"
    })
    void acteIncompatibleRefuse(TypeActe acte, EtatDent etat) {
        assertThatThrownBy(() -> ReglesCliniques.verifierCompatibilite(acte, etat, 36))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("dent 36")
                .hasMessageContaining(etat.name());
    }

    @ParameterizedTest(name = "{0} sur une dent {1} -> accepté")
    @CsvSource({
            "SOIN_CARIE, CARIEE",
            "DEVITALISATION, SAINE",
            "EMPREINTE, OBTUREE",
            "POSE_COURONNE, OBTUREE",
            "POSE_COURONNE, IMPLANT",
            "EXTRACTION, CARIEE",
            "IMPLANT, ABSENTE",
            "DETARTRAGE, COURONNE"
    })
    void acteCompatibleAccepte(TypeActe acte, EtatDent etat) {
        assertThatCode(() -> ReglesCliniques.verifierCompatibilite(acte, etat, 36)).doesNotThrowAnyException();
    }

    @Test
    void etatApresChaqueActe() {
        assertThat(ReglesCliniques.etatApres(TypeActe.DIAGNOSTIC_CARIE, EtatDent.SAINE)).isEqualTo(EtatDent.CARIEE);
        assertThat(ReglesCliniques.etatApres(TypeActe.SOIN_CARIE, EtatDent.CARIEE)).isEqualTo(EtatDent.OBTUREE);
        assertThat(ReglesCliniques.etatApres(TypeActe.EXTRACTION, EtatDent.CARIEE)).isEqualTo(EtatDent.ABSENTE);
        assertThat(ReglesCliniques.etatApres(TypeActe.IMPLANT, EtatDent.ABSENTE)).isEqualTo(EtatDent.IMPLANT);
        assertThat(ReglesCliniques.etatApres(TypeActe.POSE_COURONNE, EtatDent.OBTUREE)).isEqualTo(EtatDent.COURONNE);
        // scaling and impression do not change the state
        assertThat(ReglesCliniques.etatApres(TypeActe.DETARTRAGE, EtatDent.OBTUREE)).isEqualTo(EtatDent.OBTUREE);
        assertThat(ReglesCliniques.etatApres(TypeActe.EMPREINTE, EtatDent.CARIEE)).isEqualTo(EtatDent.CARIEE);
    }

    @Test
    void chaqueActeAUnTypeEvenement() {
        for (TypeActe acte : TypeActe.values()) {
            assertThat(ReglesCliniques.typeEvenement(acte)).isNotNull().isNotEqualTo(TypeEvenement.CORRECTION);
        }
    }

    private static EvenementDentaire evenement(TypeEvenement type, EtatDent etat, String date) {
        return new EvenementDentaire("patient-test", 46, type, etat, LocalDateTime.parse(date), 1L, null);
    }
}
