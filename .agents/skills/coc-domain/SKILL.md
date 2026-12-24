---
name: coc-domain
description: Domain knowledge about the official Clash of Clans API that ClanStats collects from - endpoints, identifiers, war states, Clan Games counters, errors, rate limits and caching - plus conventions for synthetic test fixtures. Use when implementing or testing the API client, the collector, scheduling, Clan Games or clan war processing.
---

# Clash of Clans domain

The official API is documented at `developer.clashofclans.com`. Statements
marked **(verify)** are based on observed behavior or community knowledge, not
on official documentation; confirm them before relying on them and update this
skill with the result.

## Access

- Base URL `https://api.clashofclans.com/v1`; every request sends
  `Authorization: Bearer <api key>`.
- API keys are bound to allowed source IP addresses. Each environment needs its
  own keys. A developer account can hold several keys **(verify: up to 10)**.
- Keys are configuration secrets. ClanStats reads them only from the
  `CLANSTATS_COC_API_KEYS` environment variable (comma-separated); `ApiKey` and
  `CocApiProperties` never print them. Without keys, no client is created and
  nothing is collected.

## Client

`app.clanstats.collector.cocapi.CocApiClient` is the only way to call the API.

- Every request waits for a slot from `ApiKeyPool`: one token bucket per key
  (`clanstats.coc-api.requests-per-second`, `burst`), using the key that is
  available first.
- Results are typed (`ApiResponse`): `Success`, `NotFound`, `AccessDenied`,
  `InvalidKey`, `Throttled`, `Maintenance`, `ServerError`, `BadRequest`,
  `Timeout`, `NetworkError`. The client never throws for API or network
  failures; callers decide about retries.
- A 429 pauses the key for `Retry-After` seconds or
  `clanstats.coc-api.throttle-backoff`.
- Unit-test callers with a fake `HttpTransport` and synthetic fixtures; never
  call the real API from tests.

## Identifiers

- Player and clan tags start with `#` and must be URL-encoded in paths (`%23`).
- Tags use the characters `0289PYLQGRJCUV`. Normalize input by trimming,
  upper-casing, replacing the letter `O` with `0` and adding a missing `#`.
  Reject other characters before calling the API.
- Store tags in normalized form; they identify players and clans permanently.
  Names change and may contain any Unicode text.

## Endpoints used by ClanStats

| Endpoint | Content |
|---|---|
| `GET /clans/{clanTag}` | Clan details including the member list (at most 50 members) |
| `GET /players/{playerTag}` | Player details including `achievements` |
| `GET /clans/{clanTag}/currentwar` | The current regular war |
| `GET /clans/{clanTag}/warlog` | Summaries of past wars (no attack details); requires a public war log |
| `GET /clans/{clanTag}/currentwar/leaguegroup` | The clan's current Clan War League group: season, state, clans and the war tags of each round |
| `GET /clanwarleagues/wars/{warTag}` | A Clan War League war, same shape as a current war |
| `GET /clans/{clanTag}/capitalraidseasons` | The clan's Raid Weekends, newest first (`limit=2`: the current and the previous one) |

## Responses and errors

- Timestamps use the compact format `yyyyMMdd'T'HHmmss.SSS'Z'` in UTC, for
  example `20261213T180000.000Z`. Parse them into `Instant`.
- Error responses carry a JSON body `ClientError` with `reason`, `message`,
  `type` and `detail` (official schema); the client uses `reason` and
  `message`.

| Status | Meaning | Handling |
|---|---|---|
| 400 | Invalid request | Bug: do not retry |
| 403 | Invalid key, wrong source IP, or the resource is private (for example a private war log) | `reason` `accessDenied.invalidIp` or a `message` starting with `Invalid authorization` means a key problem (`InvalidKey`, alert); other 403 responses are private data (`AccessDenied`), a normal state **(verify the reason values)** |
| 404 | Unknown tag | Mark the target as not found; do not retry quickly |
| 429 | Throttled | Back off and reduce the request rate |
| 500 | Server error | Retry with backoff |
| 503 | Maintenance | Pause all requests and retry later |

## Rate limits and caching

- The API does not document a request rate limit. Use a token bucket per key
  with a configurable rate and treat every 429 as a signal to slow down.
- Responses carry `Cache-Control: max-age` **(verify; the official schema
  documents no response headers)**. Requesting the same resource again
  before it expires returns the same data; schedule the next fetch no earlier
  than the cache expiry.

## Clan wars

- `currentwar.state` is one of `notInWar`, `preparation`, `inWar`, `warEnded`
  in observed responses. The official schema lists upper-case values instead
  (`NOT_IN_WAR`, `IN_MATCHMAKING`, `ENTER_WAR`, `MATCHED`, `PREPARATION`,
  `WAR`, `IN_WAR`, `ENDED`, `CLAN_NOT_FOUND`, `ACCESS_DENIED`). Parse states
  case-insensitively and ignoring underscores, accept both spellings and treat
  unknown values as "no war data" **(verify)**. The same applies to member
  roles: observed `member`, `admin` (elder), `coLeader`, `leader`; schema
  `MEMBER`, `ADMIN`, `COLEADER`, `LEADER`, `NOT_MEMBER`.
- The schema types a war clan's `destructionPercentage` as a float and an
  attack's as an integer; read both as decimals.
- Wars carry `preparationStartTime`, `startTime` and `endTime`, the team size,
  and for both clans their members and attacks (attacker, defender, stars,
  destruction percentage, order, duration).
- Attack details are only available from `currentwar` while the war is current.
  After the clan starts its next war, the previous one is only available as a
  summary in the war log. Fetch every war after `endTime` and retry until the
  `warEnded` state has been stored.
- A war is identified by both clan tags and its `preparationStartTime`.
- Implementation: `wars.internal.WarSnapshot` reads a response independent of
  the clan it was fetched for (the smaller tag is clan 1), so each war is
  stored once; `JooqWarQueries` derives a clan's perspective from its tag.
  `WarWinner` compares stars, then destruction. A war whose end was missed is
  stored as ended with an unknown winner.

## Clan War League

- A league season is a calendar month (`season`, for example `2026-12`). The
  group lists its clans and seven `rounds`, each with the `warTags` of all
  wars of that round; rounds not set up yet list `#0` **(verify)**. Group
  states are `preparation`, `inWar` and `ended` **(verify)**.
- The group endpoint answers 404 for a clan that is not in the league
  **(verify)**; the collector retries after `unavailable-delay`.
- A league war has the shape of a current war; the tracked clan can be
  `clan` or `opponent`. Members have one attack; responses may lack
  `attacksPerMember`, which is then 1 **(verify)**. Rounds overlap: the next
  round's preparation day is the previous round's battle day.
- Implementation: `wars.internal.LeagueGroup` and `WarSnapshot.parseLeague`;
  `LeagueTotals` sums a season (missed attacks only in ended wars).

## Raid Weekends

- Observed responses list the weekends in `items` with `paging`; the official
  schema describes a plain array. Accept both **(verify)**.
- A weekend has `state` `ongoing` or `ended` **(verify)**, `startTime`,
  `endTime`, totals (`capitalTotalLoot`, `raidsCompleted`, `totalAttacks`,
  `enemyDistrictsDestroyed`), rewards and `members`.
- `members` lists only players who attacked, with `attacks`, `attackLimit`,
  `bonusAttackLimit` and `capitalResourcesLooted`. A member who did not attack
  has the base limit of 5 attacks **(verify)**.
- Implementation: `raids.internal.RaidWeekend` (parsing) and `RaidTotals`
  (members with unused attacks).

## Clan Games

- Points are not exposed directly. The player achievement `Games Champion`
  holds the lifetime total of Clan Games points in `value`. The official
  schema types achievement names as localized objects; observed responses
  contain plain strings. Match the name as a string and treat other shapes as
  missing data **(verify)**. Season points are the
  difference between observations inside the Clan Games window.
- The first valid observation of a player only sets the baseline. Missing or
  malformed achievement data never counts as zero.
- A player who joins a clan during the event is first observed there after
  the join, so points earned before it are not credited to the new clan.
  Whether the game counts such earlier points for the new clan at all is
  unknown **(verify)**.
- Implementation: `clangames.internal.ClanGamesRules` (baseline window before
  the start, settle window after the end, cap, order independence) with
  `ClanGamesRulesTest` as the executable specification.
- The Clan Games schedule and the per-player point cap are game configuration
  that can change between seasons **(verify each season; the previous system
  assumed the 22nd to the 28th of each month and a cap of 10,000)**. Both are
  the defaults of `clanstats.clan-games.schedule`, from which
  `ClanGamesSchedule` derives the next event; keep them configurable, never
  hard-coded in logic.

## Donations

- The clan member list reports `donations` and `donationsReceived` per member
  for the current season. The game resets both when a player changes clans
  and for everyone at the end of a season **(verify the reset time)**.
- Never store counter differences that can be negative: a decrease, or a
  member missing from the previous snapshot of the clan, counts from zero; a
  reset of most active members at once counts everyone from zero and is
  logged. Seasons are calendar months (UTC) until a rule for the game's reset
  is derived from the raw snapshots (`donations.DonationSeasons`).
- Implementation: `donations.internal.DonationRules` with
  `DonationRulesTest` as the executable specification.

## Test fixtures

- Store synthetic API responses as JSON under
  `backend/src/fixtures/resources/coc/` (shared by unit and integration tests,
  read with `Fixtures.read("clan.json")`), named after endpoint and scenario,
  for example
  `currentwar-in-war.json`, `player-games-champion-missing.json`.
- Use invented but valid tags (only characters from `0289PYLQGRJCUV`, for
  example `#2PQ0LY`) and invented names. Never copy real players, clans or API
  responses with real identifiers into the repository.
- Cover edge cases explicitly: empty clans, private war logs, missing optional
  fields, maintenance responses, timestamps at season and war boundaries.
