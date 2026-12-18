package app.clanstats.donations.internal;

import static app.clanstats.jooq.Tables.DONATION_COUNTERS;
import static app.clanstats.jooq.Tables.DONATION_GAINS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;

import app.clanstats.coc.Tag;
import app.clanstats.donations.internal.DonationRules.Counters;
import app.clanstats.donations.internal.DonationRules.Gain;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** Stores donation counters and gains. */
@Component
class DonationRepository {

    private final DSLContext dsl;

    DonationRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /** When the latest snapshot of the clan was processed, if any. */
    Optional<Instant> latestSnapshot(long clanId) {
        return Optional.ofNullable(dsl.select(max(DONATION_COUNTERS.OBSERVED_AT))
                        .from(DONATION_COUNTERS)
                        .where(DONATION_COUNTERS.CLAN_ID.eq(clanId))
                        .fetchOne(0, OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    /** The counters of the members in the clan's snapshot processed at {@code at}. */
    Map<Tag, Counters> countersAt(long clanId, Instant at) {
        return dsl.select(PLAYERS.TAG, DONATION_COUNTERS.DONATED, DONATION_COUNTERS.RECEIVED)
                .from(DONATION_COUNTERS)
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(DONATION_COUNTERS.PLAYER_ID))
                .where(DONATION_COUNTERS.CLAN_ID.eq(clanId))
                .and(DONATION_COUNTERS.OBSERVED_AT.eq(utc(at)))
                .fetchMap(row -> new Tag(row.value1()), row -> new Counters(row.value2(), row.value3()));
    }

    void saveCounters(long clanId, long playerId, Counters counters, Instant at) {
        dsl.insertInto(DONATION_COUNTERS)
                .set(DONATION_COUNTERS.CLAN_ID, clanId)
                .set(DONATION_COUNTERS.PLAYER_ID, playerId)
                .set(DONATION_COUNTERS.OBSERVED_AT, utc(at))
                .set(DONATION_COUNTERS.DONATED, counters.donated())
                .set(DONATION_COUNTERS.RECEIVED, counters.received())
                .onConflict(DONATION_COUNTERS.CLAN_ID, DONATION_COUNTERS.PLAYER_ID)
                .doUpdate()
                .set(DONATION_COUNTERS.OBSERVED_AT, utc(at))
                .set(DONATION_COUNTERS.DONATED, counters.donated())
                .set(DONATION_COUNTERS.RECEIVED, counters.received())
                .execute();
    }

    void addGain(long clanId, long playerId, Gain gain, Instant from, Instant to) {
        dsl.insertInto(DONATION_GAINS)
                .set(DONATION_GAINS.CLAN_ID, clanId)
                .set(DONATION_GAINS.PLAYER_ID, playerId)
                .set(DONATION_GAINS.OBSERVED_FROM, utc(from))
                .set(DONATION_GAINS.OBSERVED_TO, utc(to))
                .set(DONATION_GAINS.DONATED, gain.donated())
                .set(DONATION_GAINS.RECEIVED, gain.received())
                .onConflictDoNothing()
                .execute();
    }

    /** The oldest observation behind the clan's stored gains and counters, if there is any. */
    Optional<Instant> earliestObservation(long clanId) {
        var row = dsl.select(
                        dsl.select(min(DONATION_GAINS.OBSERVED_FROM))
                                .from(DONATION_GAINS)
                                .where(DONATION_GAINS.CLAN_ID.eq(clanId))
                                .asField(),
                        dsl.select(min(DONATION_COUNTERS.OBSERVED_AT))
                                .from(DONATION_COUNTERS)
                                .where(DONATION_COUNTERS.CLAN_ID.eq(clanId))
                                .asField())
                .fetchSingle();
        return Stream.of(row.get(0, OffsetDateTime.class), row.get(1, OffsetDateTime.class))
                .filter(Objects::nonNull)
                .map(OffsetDateTime::toInstant)
                .min(Comparator.naturalOrder());
    }

    /** Deletes everything derived for the clan. */
    void deleteClan(long clanId) {
        dsl.deleteFrom(DONATION_GAINS).where(DONATION_GAINS.CLAN_ID.eq(clanId)).execute();
        dsl.deleteFrom(DONATION_COUNTERS)
                .where(DONATION_COUNTERS.CLAN_ID.eq(clanId))
                .execute();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
