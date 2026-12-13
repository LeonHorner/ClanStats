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
}
