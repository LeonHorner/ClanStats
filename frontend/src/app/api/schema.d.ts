// Generated from api/openapi.json by scripts/api-types.mjs. Do not edit: run `npm run api:types`.

export interface paths {
    "/api/v1/clan-games": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan Games events
         * @description All events with their rules, newest first.
         */
        get: operations["events"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tracked clans
         * @description Clans whose statistics are collected, by name.
         */
        get: operations["trackedClans"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan
         * @description Any clan known to ClanStats, tracked or not.
         */
        get: operations["clan"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/clan-games": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan Games seasons of a clan
         * @description Totals per event, newest first.
         */
        get: operations["clanSeasons"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/clan-games/{start}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan Games results of a clan
         * @description Points of each player in one event.
         */
        get: operations["clanResults"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/clan-games/{start}/days": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan Games points per day of a clan
         * @description Points per event day of the clan and of each player, players by points; both lists are empty if only the totals of the event are known.
         */
        get: operations["clanDays"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/donations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Donations of a clan
         * @description Troops donated and received per member in a period, by default the current season (calendar month, UTC).
         */
        get: operations["clanDonations"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/donations/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Donation history of a clan
         * @description Troops donated and received by all players of the clan per hour, day, week or month (UTC); by default 48 hours, 30 days, 26 weeks or 12 months up to now.
         */
        get: operations["clanHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/donations/seasons": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Donation seasons of a clan
         * @description The current season and earlier seasons with donations, newest first; seasons are calendar months (UTC).
         */
        get: operations["seasons"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/members": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Current members
         * @description Current members by role, then name.
         */
        get: operations["members"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/raid-weekends": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Raid Weekends of a clan
         * @description Clan Capital Raid Weekends with totals and unused attacks, newest first; paged by limit and cursor.
         */
        get: operations["raidWeekends"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/raid-weekends/{startTime}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Raid Weekend details
         * @description A Raid Weekend with every member: attacks, unused attacks and capital gold looted. Members who did not attack are included with all attacks unused.
         */
        get: operations["raidWeekend"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/war-league": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan War League seasons of a clan
         * @description Results, stars and used and missed attacks per league season, newest first.
         */
        get: operations["leagueSeasons"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/war-league/{season}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan War League season of a clan
         * @description The season's wars in round order and each member's attacks, stars and missed attacks.
         */
        get: operations["leagueSeason"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/wars": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Wars of a clan
         * @description Regular and Clan War League wars, newest first; paged by limit and cursor.
         */
        get: operations["wars_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clans/{tag}/wars/{preparationStartTime}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * War details
         * @description A war with all participants and their attacks.
         */
        get: operations["war"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/families": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan families
         * @description The clan families of this installation with their clans.
         */
        get: operations["families"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/families/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan family
         * @description A clan family with its clans.
         */
        get: operations["family"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/families/{id}/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan family history
         * @description Combined statistics of the family's clans over time: Clan Games points per event, ended wars per month and members at the end of each month.
         */
        get: operations["history"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/players": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Search players
         * @description Current and former members of the clans ClanStats follows or followed, by name; paged by limit and cursor.
         */
        get: operations["search"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/players/{tag}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Player
         * @description A player seen in a tracked clan, with their current clan.
         */
        get: operations["player"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/players/{tag}/clan-games": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Clan Games results of a player
         * @description Newest first; paged by limit and cursor.
         */
        get: operations["clanGames"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/players/{tag}/donations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Donations of a player per day
         * @description Troops donated and received per day (UTC), in all tracked clans; by default the last 30 days.
         */
        get: operations["playerDonations"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/players/{tag}/donations/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Donation history of a player
         * @description Troops donated and received per hour, day, week or month (UTC), in all tracked clans; by default 48 hours, 30 days, 26 weeks or 12 months up to now.
         */
        get: operations["playerHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/players/{tag}/wars": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Wars of a player
         * @description Wars the player fought for a tracked clan, newest first.
         */
        get: operations["wars"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
}
export type webhooks = Record<string, never>;
export interface components {
    schemas: {
        ClanDonationsResponse: {
            /** Format: date-time */
            from: string;
            members: components["schemas"]["MemberDonationsResponse"][];
            /** Format: date-time */
            to: string;
        };
        ClanGamesDayResponse: {
            /** Format: int32 */
            day: number;
            /** Format: date-time */
            end: string;
            /** Format: int64 */
            points: number;
            /** Format: date-time */
            start: string;
        };
        ClanGamesDaysResponse: {
            days: components["schemas"]["ClanGamesDayResponse"][];
            players: components["schemas"]["ClanGamesPlayerDaysResponse"][];
        };
        ClanGamesEventResponse: {
            /** Format: date-time */
            end: string;
            /** Format: int32 */
            pointsCap: number;
            /** Format: date-time */
            start: string;
        };
        ClanGamesLateJoinResponse: {
            /** Format: int32 */
            day: number;
            /** Format: date-time */
            joinedAt: string;
            /** Format: int64 */
            remainingSeconds: number;
        };
        ClanGamesPlayerDaysResponse: {
            name: string;
            pointsPerDay: number[];
            tag: string;
        };
        ClanGamesResultResponse: {
            lateJoin?: components["schemas"]["ClanGamesLateJoinResponse"] | null;
            name: string;
            /** Format: int32 */
            points: number;
            /**
             * Format: int64
             * @description Points of the player in every recorded event, in any clan
             */
            pointsInAllEvents: number;
            reachedCap: boolean;
            tag: string;
            /** Format: int32 */
            target?: null | number;
            /** @enum {string|null} */
            targetStatus?: "reached" | "missed" | "in_progress" | null;
        };
        ClanGamesSeasonResponse: {
            /** Format: date-time */
            end: string;
            /** Format: int32 */
            participants: number;
            /** Format: int32 */
            playersAtCap: number;
            /** Format: int32 */
            pointsCap: number;
            /** Format: date-time */
            start: string;
            /** Format: int64 */
            totalPoints: number;
        };
        ClanMemberResponse: {
            /** Format: date-time */
            joinedAt: string;
            name: string;
            role: string;
            tag: string;
            /** Format: int32 */
            townHallLevel: number;
        };
        ClanResponse: {
            badgeUrl?: string | null;
            /** @description Whether the clan was tracked before and only its history is kept */
            formerlyTracked: boolean;
            /** Format: int32 */
            memberCount: number;
            name: string;
            tag: string;
            tracked: boolean;
            /** Format: date-time */
            updatedAt: string;
        };
        ClanSummaryResponse: {
            badgeUrl?: string | null;
            /** Format: int32 */
            memberCount: number;
            name: string;
            tag: string;
            tracked: boolean;
        };
        DonationBucketResponse: {
            /** Format: int64 */
            donated: number;
            /** Format: int64 */
            received: number;
            /** Format: date-time */
            start: string;
        };
        DonationDayResponse: {
            /** Format: date */
            date: string;
            /** Format: int64 */
            donated: number;
            /** Format: int64 */
            received: number;
        };
        DonationHistoryResponse: {
            buckets: components["schemas"]["DonationBucketResponse"][];
            /** Format: date-time */
            from: string;
            /** @enum {string} */
            interval: "hour" | "day" | "week" | "month";
            /** Format: date-time */
            to: string;
        };
        DonationSeasonResponse: {
            /** Format: date-time */
            end?: string | null;
            /** Format: date-time */
            start: string;
        };
        FamilyClanGamesResponse: {
            /** Format: date-time */
            eventEnd: string;
            /** Format: date-time */
            eventStart: string;
            /** Format: int32 */
            participants: number;
            /** Format: int32 */
            playersAtCap: number;
            /** Format: int64 */
            totalPoints: number;
        };
        FamilyClanMembersResponse: {
            /**
             * Format: int32
             * @description Null if the clan's members had not been observed yet
             */
            members?: null | number;
            tag: string;
        };
        FamilyClanResponse: {
            badgeUrl?: string | null;
            /** Format: int32 */
            memberCount?: null | number;
            name?: string | null;
            tag: string;
        };
        FamilyHistoryResponse: {
            /** @description The last 12 Clan Games events, newest first */
            clanGames: components["schemas"]["FamilyClanGamesResponse"][];
            /** @description The last 12 months, newest first */
            members: components["schemas"]["FamilyMembersResponse"][];
            /** @description The last 12 months, newest first */
            wars: components["schemas"]["FamilyWarsResponse"][];
        };
        FamilyMembersResponse: {
            clans: components["schemas"]["FamilyClanMembersResponse"][];
            /**
             * Format: int32
             * @description Members at the end of the month (now for the current month), summed over the clans whose members are known
             */
            members: number;
            /** @description Calendar month, for example 2026-12 */
            month: string;
        };
        FamilyResponse: {
            clans: components["schemas"]["FamilyClanResponse"][];
            /** @description Identifies the family in URLs */
            id: string;
            name: string;
        };
        FamilyWarsResponse: {
            /** Format: int32 */
            losses: number;
            /** @description Calendar month of the wars' preparation start, for example 2026-12 */
            month: string;
            /** Format: int32 */
            ties: number;
            /**
             * Format: int32
             * @description Ended wars, regular and Clan War League
             */
            wars: number;
            /** Format: int32 */
            wins: number;
        };
        LeagueMemberResponse: {
            /** Format: int32 */
            attacks: number;
            /**
             * Format: double
             * @description Sum of the destruction of the member's attacks
             */
            destruction: number;
            /**
             * Format: int32
             * @description Attacks not used in ended wars
             */
            missedAttacks: number;
            name: string;
            /** Format: int32 */
            stars: number;
            tag: string;
            /** Format: int32 */
            wars: number;
        };
        LeagueSeasonDetailsResponse: {
            members: components["schemas"]["LeagueMemberResponse"][];
            season: components["schemas"]["LeagueSeasonResponse"];
            wars: components["schemas"]["WarResponse"][];
        };
        LeagueSeasonResponse: {
            /** Format: int32 */
            attacks: number;
            /** Format: int32 */
            losses: number;
            /**
             * Format: int32
             * @description Attacks that participants did not use in ended wars
             */
            missedAttacks: number;
            /** @description Calendar month, for example 2026-12 */
            season: string;
            /** Format: int32 */
            stars: number;
            /** @enum {string} */
            state: "preparation" | "in_war" | "ended";
            /** Format: int32 */
            ties: number;
            /** Format: int32 */
            wars: number;
            /** Format: int32 */
            wins: number;
        };
        MemberDonationsResponse: {
            /** Format: int64 */
            donated: number;
            name: string;
            /** Format: int64 */
            received: number;
            tag: string;
        };
        PageClanGamesSeasonResponse: {
            items: components["schemas"]["ClanGamesSeasonResponse"][];
            nextCursor?: string | null;
        };
        PagePlayerClanGamesSeasonResponse: {
            items: components["schemas"]["PlayerClanGamesSeasonResponse"][];
            nextCursor?: string | null;
        };
        PagePlayerSummaryResponse: {
            items: components["schemas"]["PlayerSummaryResponse"][];
            nextCursor?: string | null;
        };
        PagePlayerWarResponse: {
            items: components["schemas"]["PlayerWarResponse"][];
            nextCursor?: string | null;
        };
        PageRaidWeekendResponse: {
            items: components["schemas"]["RaidWeekendResponse"][];
            nextCursor?: string | null;
        };
        PageWarResponse: {
            items: components["schemas"]["WarResponse"][];
            nextCursor?: string | null;
        };
        PlayerClanGamesSeasonResponse: {
            clanName: string;
            clanTag: string;
            /** Format: date-time */
            end: string;
            lateJoin?: components["schemas"]["ClanGamesLateJoinResponse"] | null;
            /** Format: int32 */
            points: number;
            /** Format: int32 */
            pointsCap: number;
            /** @description Empty if only the total of the event is known */
            pointsPerDay: number[];
            reachedCap: boolean;
            /** Format: date-time */
            start: string;
            /** Format: int32 */
            target?: null | number;
            /** @enum {string|null} */
            targetStatus?: "reached" | "missed" | "in_progress" | null;
        };
        PlayerClanResponse: {
            /** Format: date-time */
            joinedAt: string;
            name: string;
            role: string;
            tag: string;
        };
        PlayerDonationsResponse: {
            days: components["schemas"]["DonationDayResponse"][];
            /** Format: date-time */
            from: string;
            /** Format: date-time */
            to: string;
        };
        PlayerResponse: {
            clan?: components["schemas"]["PlayerClanResponse"] | null;
            name: string;
            tag: string;
            /** Format: int32 */
            townHallLevel: number;
            /** Format: date-time */
            updatedAt: string;
        };
        PlayerSummaryClanResponse: {
            name: string;
            tag: string;
        };
        PlayerSummaryResponse: {
            clan?: components["schemas"]["PlayerSummaryClanResponse"] | null;
            name: string;
            tag: string;
        };
        PlayerWarResponse: {
            attacks: components["schemas"]["WarAttackResponse"][];
            /** Format: int32 */
            mapPosition: number;
            war: components["schemas"]["WarResponse"];
        };
        /** @description RFC 9457 problem details */
        Problem: {
            /** @description Identifies the request in logs */
            correlationId?: string;
            detail?: string;
            /** Format: uri-reference */
            instance?: string;
            /** Format: int32 */
            status?: number;
            title?: string;
            /** Format: uri */
            type?: string;
        };
        RaidMemberResponse: {
            /**
             * Format: int32
             * @description Attacks available, including bonus attacks
             */
            attackLimit: number;
            /** Format: int32 */
            attacks: number;
            /**
             * Format: int32
             * @description Capital gold looted
             */
            capitalLoot: number;
            name: string;
            tag: string;
            /** Format: int32 */
            unusedAttacks: number;
        };
        RaidWeekendDetailsResponse: {
            members: components["schemas"]["RaidMemberResponse"][];
            weekend: components["schemas"]["RaidWeekendResponse"];
        };
        RaidWeekendResponse: {
            /**
             * Format: int32
             * @description Members who attacked
             */
            attackers: number;
            /** Format: int32 */
            capitalTotalLoot: number;
            /**
             * Format: int32
             * @description Null while the weekend is ongoing
             */
            defensiveReward?: null | number;
            /** Format: date-time */
            endTime: string;
            /** Format: int32 */
            enemyDistrictsDestroyed: number;
            /**
             * Format: int32
             * @description Null while the weekend is ongoing
             */
            offensiveReward?: null | number;
            /** Format: int32 */
            raidsCompleted: number;
            /** Format: date-time */
            startTime: string;
            /** @enum {string} */
            state: "ongoing" | "ended";
            /** Format: int32 */
            totalAttacks: number;
            /**
             * Format: int32
             * @description Attacks still open (ongoing) or left unused (ended), including members who did not attack
             */
            unusedAttacks: number;
        };
        WarAttackResponse: {
            defenderTag: string;
            /** Format: double */
            destruction: number;
            /** Format: int32 */
            durationSeconds?: null | number;
            /** Format: int32 */
            order: number;
            /** Format: int32 */
            stars: number;
        };
        WarDetailsResponse: {
            participants: components["schemas"]["WarParticipantResponse"][];
            war: components["schemas"]["WarResponse"];
        };
        WarLeagueRoundResponse: {
            /** Format: int32 */
            round: number;
            season: string;
        };
        WarParticipantResponse: {
            attacks: components["schemas"]["WarAttackResponse"][];
            /** Format: int32 */
            mapPosition: number;
            name: string;
            side: string;
            tag: string;
            /** Format: int32 */
            townHallLevel: number;
        };
        WarResponse: {
            /** Format: int32 */
            attacksPerMember: number;
            clan: components["schemas"]["WarTeamResponse"];
            /** Format: date-time */
            endTime: string;
            league?: components["schemas"]["WarLeagueRoundResponse"] | null;
            opponent: components["schemas"]["WarTeamResponse"];
            /** Format: date-time */
            preparationStartTime: string;
            result?: string | null;
            /** Format: date-time */
            startTime: string;
            state: string;
            /** Format: int32 */
            teamSize: number;
        };
        WarTeamResponse: {
            badgeUrl?: string | null;
            /** Format: double */
            destruction: number;
            name: string;
            /** Format: int32 */
            stars: number;
            tag: string;
        };
    };
    responses: never;
    parameters: never;
    requestBodies: never;
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    events: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ClanGamesEventResponse"][];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    trackedClans: {
        parameters: {
            query?: {
                /** @description Also list clans that are no longer tracked but have statistics */
                includeFormer?: boolean;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ClanSummaryResponse"][];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    clan: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ClanResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    clanSeasons: {
        parameters: {
            query?: {
                limit?: number | null;
                cursor?: string | null;
            };
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageClanGamesSeasonResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    clanResults: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
                /** @description Start of the event (ISO 8601, UTC) */
                start: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ClanGamesResultResponse"][];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    clanDays: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
                /** @description Start of the event (ISO 8601, UTC) */
                start: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ClanGamesDaysResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    clanDonations: {
        parameters: {
            query?: {
                /** @description Start (ISO 8601, UTC), inclusive */
                from?: string | null;
                /** @description End (ISO 8601, UTC), exclusive */
                to?: string | null;
            };
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ClanDonationsResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    clanHistory: {
        parameters: {
            query?: {
                /** @description hour, day (default), week or month */
                interval?: string | null;
                /** @description Start (ISO 8601, UTC), inclusive */
                from?: string | null;
                /** @description End (ISO 8601, UTC), exclusive */
                to?: string | null;
            };
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DonationHistoryResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    seasons: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DonationSeasonResponse"][];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    members: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ClanMemberResponse"][];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    raidWeekends: {
        parameters: {
            query?: {
                limit?: number | null;
                cursor?: string | null;
            };
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageRaidWeekendResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    raidWeekend: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
                /** @description Start of the weekend (ISO 8601, UTC) */
                startTime: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["RaidWeekendDetailsResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    leagueSeasons: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LeagueSeasonResponse"][];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    leagueSeason: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
                /** @description League season as a calendar month, for example 2026-12 */
                season: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LeagueSeasonDetailsResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    wars_1: {
        parameters: {
            query?: {
                limit?: number | null;
                cursor?: string | null;
                /** @description Only regular or only Clan War League wars; all if omitted */
                type?: "regular" | "league";
            };
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageWarResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    war: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Clan tag, with or without # */
                tag: string;
                /** @description Start of the preparation day (ISO 8601, UTC) */
                preparationStartTime: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["WarDetailsResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    families: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["FamilyResponse"][];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    family: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Family id */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["FamilyResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    history: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Family id */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["FamilyHistoryResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    search: {
        parameters: {
            query: {
                /** @description Part of the name or tag, 2 to 50 characters; upper and lower case are the same */
                query: string;
                limit?: number | null;
                cursor?: string | null;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PagePlayerSummaryResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    player: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Player tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PlayerResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    clanGames: {
        parameters: {
            query?: {
                limit?: number | null;
                cursor?: string | null;
            };
            header?: never;
            path: {
                /** @description Player tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PagePlayerClanGamesSeasonResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    playerDonations: {
        parameters: {
            query?: {
                /** @description Start (ISO 8601, UTC), inclusive */
                from?: string | null;
                /** @description End (ISO 8601, UTC), exclusive */
                to?: string | null;
            };
            header?: never;
            path: {
                /** @description Player tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PlayerDonationsResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    playerHistory: {
        parameters: {
            query?: {
                /** @description hour, day (default), week or month */
                interval?: string | null;
                /** @description Start (ISO 8601, UTC), inclusive */
                from?: string | null;
                /** @description End (ISO 8601, UTC), exclusive */
                to?: string | null;
            };
            header?: never;
            path: {
                /** @description Player tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DonationHistoryResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    wars: {
        parameters: {
            query?: {
                limit?: number | null;
                cursor?: string | null;
            };
            header?: never;
            path: {
                /** @description Player tag, with or without # */
                tag: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PagePlayerWarResponse"];
                };
            };
            /** @description Client error */
            "4XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Server error */
            "5XX": {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
}
