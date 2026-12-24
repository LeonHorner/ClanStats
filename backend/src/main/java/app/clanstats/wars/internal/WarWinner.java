package app.clanstats.wars.internal;

import java.math.BigDecimal;
import java.util.Locale;

/** Which clan won an ended war, stored in lower case. */
enum WarWinner {
    CLAN_1,
    CLAN_2,
    TIE;

    String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    static WarWinner fromValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }

    /** More stars win; equal stars are decided by destruction; equal both is a tie. */
    static WarWinner of(int clan1Stars, int clan2Stars, BigDecimal clan1Destruction, BigDecimal clan2Destruction) {
        int byStars = Integer.compare(clan1Stars, clan2Stars);
        int comparison = byStars != 0 ? byStars : clan1Destruction.compareTo(clan2Destruction);
        if (comparison > 0) {
            return CLAN_1;
        }
        return comparison < 0 ? CLAN_2 : TIE;
    }

    /** The result for clan 1 ({@code first}) or clan 2: {@code win}, {@code lose} or {@code tie}. */
    String resultFor(boolean first) {
        if (this == TIE) {
            return "tie";
        }
        return (this == CLAN_1) == first ? "win" : "lose";
    }
}
