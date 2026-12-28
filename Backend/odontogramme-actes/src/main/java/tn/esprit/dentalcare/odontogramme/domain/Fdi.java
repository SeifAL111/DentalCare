package tn.esprit.dentalcare.odontogramme.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * FDI tooth numbering (permanent teeth).
 * The first digit is the quadrant (1 to 4), the second the position in the quadrant (1 to 8):
 * 11-18 upper right, 21-28 upper left, 31-38 lower left, 41-48 lower right.
 */
public final class Fdi {

    /** The 32 permanent teeth, in ascending order: 11..18, 21..28, 31..38, 41..48. */
    public static final List<Integer> TOUTES_LES_DENTS;

    static {
        List<Integer> dents = new ArrayList<>();
        for (int quadrant = 1; quadrant <= 4; quadrant++) {
            for (int position = 1; position <= 8; position++) {
                dents.add(quadrant * 10 + position);
            }
        }
        TOUTES_LES_DENTS = Collections.unmodifiableList(dents);
    }

    private Fdi() {
    }

    public static boolean estValide(Integer dent) {
        if (dent == null) {
            return false;
        }
        int quadrant = dent / 10;
        int position = dent % 10;
        return quadrant >= 1 && quadrant <= 4 && position >= 1 && position <= 8;
    }
}
