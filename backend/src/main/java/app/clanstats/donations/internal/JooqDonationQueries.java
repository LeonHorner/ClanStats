package app.clanstats.donations.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.DONATION_GAINS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.sum;

import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import app.clanstats.donations.DonationQueries;
import app.clanstats.donations.DonationSeasons;
import app.clanstats.donations.Interval;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record3;
import org.jooq.Result;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class JooqDonationQueries implements DonationQueries {

    private static final Comparator<MemberDonationsView> ORDER = Comparator.comparingLong(MemberDonationsView::donated)
            .reversed()
            .thenComparing(
                    Comparator.comparingLong(MemberDonationsView::received).reversed())
            .thenComparing(MemberDonationsView::playerName)
            .thenComparing(view -> view.playerTag().value());

    private final DSLContext dsl;
    private final ClanQueries clans;
    private final Clock clock;

    JooqDonationQueries(DSLContext dsl, ClanQueries clans, Clock clock) {
        this.dsl = dsl;
        this.clans = clans;
        this.clock = clock;
    }

    @Override
    public Optional<ClanDonationsView> clanDonations(Tag clanTag, Instant from, Instant to) {
        var members = clans.members(clanTag);
        if (members.isEmpty()) {
            return Optional.empty();
        }
        Map<Tag, MemberDonationsView> byPlayer = new LinkedHashMap<>();
        members.get()
                .forEach(member ->
                        byPlayer.put(member.tag(), new MemberDonationsView(member.tag(), member.name(), 0, 0)));
        dsl.select(PLAYERS.TAG, PLAYERS.NAME, sum(DONATION_GAINS.DONATED), sum(DONATION_GAINS.RECEIVED))
                .from(DONATION_GAINS)
                .join(CLANS)
                .on(CLANS.ID.eq(DONATION_GAINS.CLAN_ID))
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(DONATION_GAINS.PLAYER_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .and(DONATION_GAINS.OBSERVED_TO.ge(utc(from)))
                .and(DONATION_GAINS.OBSERVED_TO.lt(utc(to)))
                .groupBy(PLAYERS.TAG, PLAYERS.NAME)
                .forEach(row -> {
                    Tag tag = new Tag(row.value1());
                    byPlayer.put(
                            tag, new MemberDonationsView(tag, row.value2(), total(row.value3()), total(row.value4())));
                });
        List<MemberDonationsView> sorted = new ArrayList<>(byPlayer.values());
        sorted.sort(ORDER);
        return Optional.of(new ClanDonationsView(from, to, List.copyOf(sorted)));
    }

    @Override
    public List<SeasonView> seasons(Tag clanTag) {
        Field<LocalDate> month =
                field("date_trunc('month', {0} at time zone 'UTC')::date", LocalDate.class, DONATION_GAINS.OBSERVED_TO);
        LocalDate current = DonationSeasons.monthOf(clock.instant());
        Set<LocalDate> months = new TreeSet<>(Comparator.reverseOrder());
        months.add(current);
        dsl.selectDistinct(month)
                .from(DONATION_GAINS)
                .join(CLANS)
                .on(CLANS.ID.eq(DONATION_GAINS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .forEach(row -> months.add(row.value1()));
        return months.stream()
                .map(first -> new SeasonView(
                        DonationSeasons.start(first),
                        first.equals(current) ? null : DonationSeasons.start(first.plusMonths(1))))
                .toList();
    }

    @Override
    public List<DayView> playerDays(Tag playerTag, Instant from, Instant to) {
        Field<LocalDate> day = field("({0} at time zone 'UTC')::date", LocalDate.class, DONATION_GAINS.OBSERVED_TO);
        return dsl.select(day, sum(DONATION_GAINS.DONATED), sum(DONATION_GAINS.RECEIVED))
                .from(DONATION_GAINS)
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(DONATION_GAINS.PLAYER_ID))
                .where(PLAYERS.TAG.eq(playerTag.value()))
                .and(DONATION_GAINS.OBSERVED_TO.ge(utc(from)))
                .and(DONATION_GAINS.OBSERVED_TO.lt(utc(to)))
                .groupBy(day)
                .orderBy(day)
                .fetch(row -> new DayView(row.value1(), total(row.value2()), total(row.value3())));
    }

    @Override
    public List<BucketView> playerHistory(Tag playerTag, Instant from, Instant to, Interval interval, int maxBuckets) {
        List<Instant> starts = interval.starts(from, to, maxBuckets);
        return buckets(starts, interval, gains(PLAYERS.TAG.eq(playerTag.value()), from, to));
    }

    @Override
    public Optional<List<BucketView>> clanHistory(
            Tag clanTag, Instant from, Instant to, Interval interval, int maxBuckets) {
        List<Instant> starts = interval.starts(from, to, maxBuckets);
        if (clans.clan(clanTag).isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(buckets(starts, interval, gains(CLANS.TAG.eq(clanTag.value()), from, to)));
    }

    private Result<Record3<OffsetDateTime, Integer, Integer>> gains(Condition who, Instant from, Instant to) {
        return dsl.select(DONATION_GAINS.OBSERVED_TO, DONATION_GAINS.DONATED, DONATION_GAINS.RECEIVED)
                .from(DONATION_GAINS)
                .join(CLANS)
                .on(CLANS.ID.eq(DONATION_GAINS.CLAN_ID))
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(DONATION_GAINS.PLAYER_ID))
                .where(who)
                .and(DONATION_GAINS.OBSERVED_TO.ge(utc(from)))
                .and(DONATION_GAINS.OBSERVED_TO.lt(utc(to)))
                .fetch();
    }

    private static List<BucketView> buckets(
            List<Instant> starts, Interval interval, Result<Record3<OffsetDateTime, Integer, Integer>> gains) {
        Map<Instant, long[]> totals = new LinkedHashMap<>();
        starts.forEach(start -> totals.put(start, new long[2]));
        for (var gain : gains) {
            long[] total = totals.get(interval.start(gain.value1().toInstant()));
            if (total != null) {
                total[0] += gain.value2();
                total[1] += gain.value3();
            }
        }
        return totals.entrySet().stream()
                .map(entry -> new BucketView(entry.getKey(), entry.getValue()[0], entry.getValue()[1]))
                .toList();
    }

    private static long total(@Nullable BigDecimal sum) {
        return sum == null ? 0 : sum.longValueExact();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
