package app.clanstats.collector.cocapi;

import app.clanstats.coc.Tag;

/** The Clash of Clans API endpoints used by the collector. */
public interface CocApi {

    /** Clan details including the member list. */
    ApiResponse clan(Tag tag) throws InterruptedException;

    /** Player details including achievements. */
    ApiResponse player(Tag tag) throws InterruptedException;

    /** The clan's current regular war. */
    ApiResponse currentWar(Tag tag) throws InterruptedException;

    /** The clan's current Clan War League group with the war tags of each round. */
    ApiResponse leagueGroup(Tag clanTag) throws InterruptedException;

    /** A Clan War League war, identified by its war tag. */
    ApiResponse leagueWar(Tag warTag) throws InterruptedException;

    /** The clan's latest Raid Weekends in the Clan Capital, newest first. */
    ApiResponse capitalRaids(Tag clanTag) throws InterruptedException;
}
