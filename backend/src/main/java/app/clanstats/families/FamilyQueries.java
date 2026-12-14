package app.clanstats.families;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Read access to clan families for the HTTP API. */
public interface FamilyQueries {

    /** A family with its clans in the configured order. */
    record FamilyView(String id, String name, List<Tag> clans) {}

    /** The family's Clan Games points of one event, summed over its clans. */
    record ClanGamesView(Instant eventStart, Instant eventEnd, long totalPoints, int participants, int playersAtCap) {}

    /** The family's ended wars prepared in one month, regular and Clan War League. */
    record WarMonthView(YearMonth month, int wars, int wins, int losses, int ties) {}

    /**
     * The members of a clan at the end of a month (or now, for the current month).
     *
     * @param members null if the clan's members had not been observed yet then
     */
    record ClanMembersView(Tag clan, @Nullable Integer members) {}

    /** The family's members at the end of a month: the sum of the clans whose members are known. */
    record MembersMonthView(YearMonth month, int members, List<ClanMembersView> clans) {}

    /** The family's development, newest first: the last 12 Clan Games events and the last 12 months. */
    record FamilyHistoryView(List<ClanGamesView> clanGames, List<WarMonthView> wars, List<MembersMonthView> members) {}

    /** All families in the configured order. */
    List<FamilyView> families();

    Optional<FamilyView> family(String id);

    Optional<FamilyHistoryView> history(String id);
}
