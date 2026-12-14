package app.clanstats.donations.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.DONATION_GAINS;
import static app.clanstats.jooq.Tables.DONATION_SEASONS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.lead;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.sum;

import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import app.clanstats.donations.DonationQueries;
import java.math.BigDecimal;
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
import org.jooq.DSLContext;
import org.jooq.Field;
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

    JooqDonationQueries(DSLContext dsl, ClanQueries clans) {
        this.dsl = dsl;
        this.clans = clans;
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
    public Optional<Instant> seasonStart(Tag clanTag, Instant at) {
        return Optional.ofNullable(dsl.select(max(DONATION_SEASONS.STARTED_AT))
                        .from(DONATION_SEASONS)
                        .join(CLANS)
                        .on(CLANS.ID.eq(DONATION_SEASONS.CLAN_ID))
                        .where(CLANS.TAG.eq(clanTag.value()))
                        .and(DONATION_SEASONS.STARTED_AT.le(utc(at)))
                        .fetchOne(0, OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    @Override
    public List<SeasonView> seasons(Tag clanTag) {
        Field<OffsetDateTime> end = lead(DONATION_SEASONS.STARTED_AT).over().orderBy(DONATION_SEASONS.STARTED_AT);
        return dsl.select(DONATION_SEASONS.STARTED_AT, end)
                .from(DONATION_SEASONS)
                .join(CLANS)
                .on(CLANS.ID.eq(DONATION_SEASONS.CLAN_ID))
                .where(CLANS.TAG.eq(clanTag.value()))
                .orderBy(DONATION_SEASONS.STARTED_AT.desc())
                .fetch(row -> new SeasonView(row.value1().toInstant(), instant(row.value2())));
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

    private static @Nullable Instant instant(@Nullable OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }

    private static long total(@Nullable BigDecimal sum) {
        return sum == null ? 0 : sum.longValueExact();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
