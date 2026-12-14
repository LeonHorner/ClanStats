package app.clanstats.collector.jobs;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the collector ({@code clanstats.collector}).
 *
 * @param workers number of concurrent job workers; with 0, jobs run only on demand (in tests)
 * @param idlePollInterval how long an idle worker waits before looking for due jobs again
 * @param lease how long a claimed job may run before another worker may claim it again
 * @param clanInterval time between fetches of a clan
 * @param playerInterval time between fetches of a player outside intensive periods
 * @param playerIntensiveInterval time between fetches of a player during intensive periods such as Clan Games
 * @param boundaryMargin players are fetched this long before an intensive period starts and after it ends
 * @param warInterval time between fetches of a war in progress
 * @param warIdleInterval time between fetches when a clan is not in a war in progress
 * @param warEndDelay a war is fetched this long after its scheduled start and end
 * @param retryBase delay after the first failed attempt; doubles with every further attempt
 * @param retryMax upper limit of the retry delay
 * @param maintenanceDelay delay after the API reported maintenance
 * @param unavailableDelay delay after the API reported a resource as missing, private or invalid
 * @param playerJobExpiry player jobs not requested by any clan fetch, and league war jobs not listed in any
 *     league group fetch, for this long are removed
 * @param raidInterval time between fetches of a clan's Raid Weekends while one is ongoing
 * @param raidIdleInterval time between fetches of a clan's Raid Weekends between weekends
 */
@ConfigurationProperties("clanstats.collector")
public record CollectorProperties(
        int workers,
        Duration idlePollInterval,
        Duration lease,
        Duration clanInterval,
        Duration playerInterval,
        Duration playerIntensiveInterval,
        Duration boundaryMargin,
        Duration warInterval,
        Duration warIdleInterval,
        Duration warEndDelay,
        Duration retryBase,
        Duration retryMax,
        Duration maintenanceDelay,
        Duration unavailableDelay,
        Duration playerJobExpiry,
        Duration raidInterval,
        Duration raidIdleInterval) {}
