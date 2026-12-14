package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.ClanDonationsResponse;
import app.clanstats.api.internal.ApiResponses.DonationBucketResponse;
import app.clanstats.api.internal.ApiResponses.DonationDayResponse;
import app.clanstats.api.internal.ApiResponses.DonationHistoryResponse;
import app.clanstats.api.internal.ApiResponses.DonationSeasonResponse;
import app.clanstats.api.internal.ApiResponses.MemberDonationsResponse;
import app.clanstats.api.internal.ApiResponses.PlayerDonationsResponse;
import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import app.clanstats.donations.DonationQueries;
import app.clanstats.donations.DonationSeasons;
import app.clanstats.donations.Interval;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@io.swagger.v3.oas.annotations.tags.Tag(name = "Donations")
class DonationsController {

    private static final Duration DEFAULT_PERIOD = Duration.ofDays(30);
    private static final int MAX_BUCKETS = 1_000;

    private final ClanQueries clans;
    private final DonationQueries donations;
    private final Clock clock;

    DonationsController(ClanQueries clans, DonationQueries donations, Clock clock) {
        this.clans = clans;
        this.donations = donations;
        this.clock = clock;
    }

    @GetMapping("/api/v1/clans/{tag}/donations")
    @Operation(
            summary = "Donations of a clan",
            description =
                    "Troops donated and received per member in a period, by default the current season (calendar month, UTC).")
    ClanDonationsResponse clanDonations(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @RequestParam(required = false) @Parameter(description = "Start (ISO 8601, UTC), inclusive") @Nullable
                    String from,
            @RequestParam(required = false) @Parameter(description = "End (ISO 8601, UTC), exclusive") @Nullable
                    String to) {
        Tag clanTag = knownClan(tag);
        Instant end = to == null ? clock.instant() : ApiParameters.instant("to", to);
        Instant start = from == null ? DonationSeasons.startBefore(end) : ApiParameters.instant("from", from);
        requirePeriod(start, end);
        var view = donations.clanDonations(clanTag, start, end).orElseThrow(() -> ClansController.notFound(clanTag));
        return new ClanDonationsResponse(
                view.from(),
                view.to(),
                view.members().stream()
                        .map(member -> new MemberDonationsResponse(
                                member.playerTag().value(), member.playerName(), member.donated(), member.received()))
                        .toList());
    }

    @GetMapping("/api/v1/clans/{tag}/donations/seasons")
    @Operation(
            summary = "Donation seasons of a clan",
            description = "The current season and earlier seasons with donations, newest first; seasons are calendar"
                    + " months (UTC).")
    List<DonationSeasonResponse> seasons(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag) {
        Tag clanTag = knownClan(tag);
        return donations.seasons(clanTag).stream()
                .map(season -> new DonationSeasonResponse(season.start(), season.end()))
                .toList();
    }

    @GetMapping("/api/v1/players/{tag}/donations")
    @Operation(
            summary = "Donations of a player per day",
            description =
                    "Troops donated and received per day (UTC), in all tracked clans; by default the last 30 days.")
    PlayerDonationsResponse playerDonations(
            @PathVariable @Parameter(description = "Player tag, with or without #") String tag,
            @RequestParam(required = false) @Parameter(description = "Start (ISO 8601, UTC), inclusive") @Nullable
                    String from,
            @RequestParam(required = false) @Parameter(description = "End (ISO 8601, UTC), exclusive") @Nullable
                    String to) {
        Tag playerTag = ApiParameters.tag(tag);
        Instant end = to == null ? clock.instant() : ApiParameters.instant("to", to);
        Instant start = from == null ? end.minus(DEFAULT_PERIOD) : ApiParameters.instant("from", from);
        requirePeriod(start, end);
        return new PlayerDonationsResponse(
                start,
                end,
                donations.playerDays(playerTag, start, end).stream()
                        .map(day -> new DonationDayResponse(day.date(), day.donated(), day.received()))
                        .toList());
    }

    @GetMapping("/api/v1/clans/{tag}/donations/history")
    @Operation(
            summary = "Donation history of a clan",
            description = "Troops donated and received by all players of the clan per hour, day, week or month (UTC);"
                    + " by default 48 hours, 30 days, 26 weeks or 12 months up to now.")
    DonationHistoryResponse clanHistory(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @RequestParam(required = false) @Parameter(description = "hour, day (default), week or month") @Nullable
                    String interval,
            @RequestParam(required = false) @Parameter(description = "Start (ISO 8601, UTC), inclusive") @Nullable
                    String from,
            @RequestParam(required = false) @Parameter(description = "End (ISO 8601, UTC), exclusive") @Nullable
                    String to) {
        Tag clanTag = knownClan(tag);
        var period = HistoryPeriod.of(interval, from, to, clock);
        var buckets = history(() ->
                        donations.clanHistory(clanTag, period.from(), period.to(), period.interval(), MAX_BUCKETS))
                .orElseThrow(() -> ClansController.notFound(clanTag));
        return period.response(buckets);
    }

    @GetMapping("/api/v1/players/{tag}/donations/history")
    @Operation(
            summary = "Donation history of a player",
            description = "Troops donated and received per hour, day, week or month (UTC), in all tracked clans;"
                    + " by default 48 hours, 30 days, 26 weeks or 12 months up to now.")
    DonationHistoryResponse playerHistory(
            @PathVariable @Parameter(description = "Player tag, with or without #") String tag,
            @RequestParam(required = false) @Parameter(description = "hour, day (default), week or month") @Nullable
                    String interval,
            @RequestParam(required = false) @Parameter(description = "Start (ISO 8601, UTC), inclusive") @Nullable
                    String from,
            @RequestParam(required = false) @Parameter(description = "End (ISO 8601, UTC), exclusive") @Nullable
                    String to) {
        Tag playerTag = ApiParameters.tag(tag);
        var period = HistoryPeriod.of(interval, from, to, clock);
        return period.response(history(
                () -> donations.playerHistory(playerTag, period.from(), period.to(), period.interval(), MAX_BUCKETS)));
    }

    /** A requested history period with its interval, defaults applied. */
    private record HistoryPeriod(Interval interval, Instant from, Instant to) {

        static HistoryPeriod of(@Nullable String interval, @Nullable String from, @Nullable String to, Clock clock) {
            Interval parsed = interval == null
                    ? Interval.DAY
                    : Interval.parse(interval)
                            .orElseThrow(() -> new BadRequestException("interval must be hour, day, week or month"));
            Instant end = to == null ? clock.instant() : ApiParameters.instant("to", to);
            Instant start = from == null ? parsed.defaultFrom(end) : ApiParameters.instant("from", from);
            requirePeriod(start, end);
            return new HistoryPeriod(parsed, start, end);
        }

        DonationHistoryResponse response(List<DonationQueries.BucketView> buckets) {
            return new DonationHistoryResponse(
                    from,
                    to,
                    interval.apiName(),
                    buckets.stream()
                            .map(bucket ->
                                    new DonationBucketResponse(bucket.start(), bucket.donated(), bucket.received()))
                            .toList());
        }
    }

    private static <T> T history(Supplier<T> query) {
        try {
            return query.get();
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage() + "; choose a shorter period or a longer interval");
        }
    }

    private static void requirePeriod(Instant from, Instant to) {
        if (!from.isBefore(to)) {
            throw new BadRequestException("from must be before to");
        }
    }

    private Tag knownClan(String tag) {
        Tag clanTag = ApiParameters.tag(tag);
        if (clans.clan(clanTag).isEmpty()) {
            throw ClansController.notFound(clanTag);
        }
        return clanTag;
    }
}
