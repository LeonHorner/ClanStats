package app.clanstats.wars.internal;

import java.math.BigDecimal;
import java.util.Locale;

/** Outcome of an ended war for the tracked clan, stored in lower case. */
enum WarResult {
    WIN,
    LOSE,
    TIE;

    String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** More stars win; equal stars are decided by destruction; equal both is a tie. */
    static WarResult of(int clanStars, int opponentStars, BigDecimal clanDestruction, BigDecimal opponentDestruction) {
        int byStars = Integer.compare(clanStars, opponentStars);
        int comparison = byStars != 0 ? byStars : clanDestruction.compareTo(opponentDestruction);
        if (comparison > 0) {
            return WIN;
        }
        return comparison < 0 ? LOSE : TIE;
    }
}
