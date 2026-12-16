package app.clanstats.collector;

import app.clanstats.coc.Tag;

/**
 * A player is excluded from collection on their request: modules delete what they stored about the
 * player. Published when the player is added to {@code CLANSTATS_EXCLUDED_PLAYERS}, and again daily
 * for every excluded player, so that data brought back by an event from before the exclusion is
 * deleted as well. Handling it twice must be harmless.
 */
public record PlayerExcluded(Tag playerTag) {}
