package app.clanstats.collector.snapshots;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.noCondition;

import app.clanstats.coc.Tag;
import app.clanstats.collector.CapitalRaidsSnapshotStored;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.LeagueGroupSnapshotStored;
import app.clanstats.collector.LeagueWarSnapshotStored;
import app.clanstats.collector.PlayerSnapshotStored;
import app.clanstats.collector.SnapshotHistory;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.jooq.tables.records.ApiSnapshotsRecord;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Stores raw API responses in {@code api_snapshots}: successful responses with their body, and
 * responses that report the resource as missing or private with their status only. Responses about
 * the API itself (throttling, maintenance, errors) describe no resource and are not stored.
 */
@Component
public class SnapshotStore implements SnapshotHistory {

    private final DSLContext dsl;

    SnapshotStore(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Stores a response and returns the snapshot id.
     *
     * @throws IllegalArgumentException for responses that describe no resource
     */
    public long store(String resource, Tag tag, ApiResponse response) {
        return switch (response) {
            case ApiResponse.Success success ->
                insert(resource, tag, success.status(), success.fetchedAt(), JSONB.valueOf(success.body()));
            case ApiResponse.NotFound notFound -> insert(resource, tag, 404, notFound.fetchedAt(), null);
            case ApiResponse.AccessDenied denied -> insert(resource, tag, 403, denied.fetchedAt(), null);
            default -> throw new IllegalArgumentException("Not a resource response: " + response);
        };
    }

    /**
     * The time of the latest successful response about each of the given targets since {@code
     * since}; targets without one are missing.
     */
    public Map<Tag, Instant> latestSuccess(String resource, Collection<Tag> tags, Instant since) {
        var latest = max(API_SNAPSHOTS.FETCHED_AT);
        return dsl.select(API_SNAPSHOTS.RESOURCE_TAG, latest)
                .from(API_SNAPSHOTS)
                .where(API_SNAPSHOTS.RESOURCE.eq(resource))
                .and(API_SNAPSHOTS.RESOURCE_TAG.in(tags.stream().map(Tag::value).toList()))
                .and(API_SNAPSHOTS.STATUS_CODE.eq(200))
                .and(API_SNAPSHOTS.FETCHED_AT.ge(since.atOffset(ZoneOffset.UTC)))
                .groupBy(API_SNAPSHOTS.RESOURCE_TAG)
                .fetchMap(
                        row -> new Tag(row.value1()),
                        row -> Objects.requireNonNull(row.value2()).toInstant());
    }

    @Override
    public void forEachClanSnapshot(Tag clanTag, Instant from, Instant to, Consumer<ClanSnapshotStored> action) {
        forEach(
                "clan",
                API_SNAPSHOTS.RESOURCE_TAG.eq(clanTag.value()),
                from,
                to,
                row -> action.accept(new ClanSnapshotStored(
                        row.getId(),
                        new Tag(row.getResourceTag()),
                        row.getFetchedAt().toInstant(),
                        payload(row))));
    }

    @Override
    public Optional<Instant> oldestFetchedAt() {
        return Optional.ofNullable(dsl.select(min(API_SNAPSHOTS.FETCHED_AT))
                        .from(API_SNAPSHOTS)
                        .fetchOne(0, OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
    }

    @Override
    public void forEachPlayerSnapshot(Instant from, Instant to, Consumer<PlayerSnapshotStored> action) {
        forEach(
                "player",
                noCondition(),
                from,
                to,
                row -> action.accept(new PlayerSnapshotStored(
                        row.getId(),
                        new Tag(row.getResourceTag()),
                        row.getFetchedAt().toInstant(),
                        payload(row))));
    }

    @Override
    public void forEachCurrentWarSnapshot(Instant from, Instant to, Consumer<CurrentWarSnapshotStored> action) {
        forEach(
                "current_war",
                noCondition(),
                from,
                to,
                row -> action.accept(new CurrentWarSnapshotStored(
                        row.getId(),
                        new Tag(row.getResourceTag()),
                        row.getFetchedAt().toInstant(),
                        payload(row))));
    }

    @Override
    public void forEachCapitalRaidsSnapshot(
            Tag clanTag, Instant from, Instant to, Consumer<CapitalRaidsSnapshotStored> action) {
        forEach(
                "capital_raids",
                API_SNAPSHOTS.RESOURCE_TAG.eq(clanTag.value()),
                from,
                to,
                row -> action.accept(new CapitalRaidsSnapshotStored(
                        row.getId(),
                        new Tag(row.getResourceTag()),
                        row.getFetchedAt().toInstant(),
                        payload(row))));
    }

    @Override
    public void forEachLeagueGroupSnapshot(Instant from, Instant to, Consumer<LeagueGroupSnapshotStored> action) {
        forEach(
                "league_group",
                noCondition(),
                from,
                to,
                row -> action.accept(new LeagueGroupSnapshotStored(
                        row.getId(),
                        new Tag(row.getResourceTag()),
                        row.getFetchedAt().toInstant(),
                        payload(row))));
    }

    @Override
    public void forEachLeagueWarSnapshot(Instant from, Instant to, Consumer<LeagueWarSnapshotStored> action) {
        forEach(
                "league_war",
                noCondition(),
                from,
                to,
                row -> action.accept(new LeagueWarSnapshotStored(
                        row.getId(),
                        new Tag(row.getResourceTag()),
                        row.getFetchedAt().toInstant(),
                        payload(row))));
    }

    private void forEach(
            String resource, Condition condition, Instant from, Instant to, Consumer<ApiSnapshotsRecord> action) {
        try (var rows = dsl.selectFrom(API_SNAPSHOTS)
                .where(API_SNAPSHOTS.RESOURCE.eq(resource))
                .and(condition)
                .and(API_SNAPSHOTS.STATUS_CODE.eq(200))
                .and(API_SNAPSHOTS.PAYLOAD.isNotNull())
                .and(API_SNAPSHOTS.FETCHED_AT.ge(from.atOffset(ZoneOffset.UTC)))
                .and(API_SNAPSHOTS.FETCHED_AT.lt(to.atOffset(ZoneOffset.UTC)))
                .orderBy(API_SNAPSHOTS.FETCHED_AT, API_SNAPSHOTS.ID)
                .fetchSize(500)
                .fetchLazy()) {
            rows.forEach(action);
        }
    }

    private static String payload(ApiSnapshotsRecord row) {
        return Objects.requireNonNull(row.getPayload()).data();
    }

    private long insert(String resource, Tag tag, int status, Instant fetchedAt, @Nullable JSONB payload) {
        return dsl.insertInto(API_SNAPSHOTS)
                .set(API_SNAPSHOTS.RESOURCE, resource)
                .set(API_SNAPSHOTS.RESOURCE_TAG, tag.value())
                .set(API_SNAPSHOTS.STATUS_CODE, status)
                .set(API_SNAPSHOTS.FETCHED_AT, fetchedAt.atOffset(ZoneOffset.UTC))
                .set(API_SNAPSHOTS.PAYLOAD, payload)
                .returning(API_SNAPSHOTS.ID)
                .fetchSingle()
                .getId();
    }
}
