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
- Keys are configuration secrets: read them from the environment, never log or
  commit them.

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
| `GET /clans/{clanTag}/currentwar/leaguegroup` and `GET /clanwarleagues/wars/{warTag}` | Clan War League (later) |
| `GET /clans/{clanTag}/capitalraidseasons` | Raid weekends (later) |

## Responses and errors

- Timestamps use the compact format `yyyyMMdd'T'HHmmss.SSS'Z'` in UTC, for
  example `20261213T180000.000Z`. Parse them into `Instant`.
- Error responses carry a JSON body with `reason` and `message`.

| Status | Meaning | Handling |
|---|---|---|
| 400 | Invalid request | Bug: do not retry |
| 403 | Invalid key, wrong source IP, or the resource is private (for example a private war log) | Distinguish by `reason`; key problems alert, private data is a normal state |
| 404 | Unknown tag | Mark the target as not found; do not retry quickly |
| 429 | Throttled | Back off and reduce the request rate |
| 500 | Server error | Retry with backoff |
| 503 | Maintenance | Pause all requests and retry later |

## Rate limits and caching

- The API does not document a request rate limit. Use a token bucket per key
  with a configurable rate and treat every 429 as a signal to slow down.
- Responses carry `Cache-Control: max-age`. Requesting the same resource again
  before it expires returns the same data; schedule the next fetch no earlier
  than the cache expiry.

## Clan wars

- `currentwar.state` is one of `notInWar`, `preparation`, `inWar`, `warEnded`.
- Wars carry `preparationStartTime`, `startTime` and `endTime`, the team size,
  and for both clans their members and attacks (attacker, defender, stars,
  destruction percentage, order, duration).
- Attack details are only available from `currentwar` while the war is current.
  After the clan starts its next war, the previous one is only available as a
  summary in the war log. Fetch every war after `endTime` and retry until the
  `warEnded` state has been stored.
- A war is identified by both clan tags and its `preparationStartTime`.

## Clan Games

- Points are not exposed directly. The player achievement `Games Champion`
  holds the lifetime total of Clan Games points; season points are the
  difference between observations inside the Clan Games window.
- The first valid observation of a player only sets the baseline. Missing or
  malformed achievement data never counts as zero.
- The Clan Games schedule and the per-player point cap are game configuration
  that can change between seasons **(verify each season; the previous system
  assumed the 22nd to the 28th of each month and a cap of 10,000)**. Keep both
  configurable, never hard-coded in logic.

## Test fixtures

- Store synthetic API responses as JSON under `backend/src/test/resources/coc/`,
  named after endpoint and scenario, for example
  `currentwar-in-war.json`, `player-games-champion-missing.json`.
- Use invented but valid tags (only characters from `0289PYLQGRJCUV`, for
  example `#2PQ0LY`) and invented names. Never copy real players, clans or API
  responses with real identifiers into the repository.
- Cover edge cases explicitly: empty clans, private war logs, missing optional
  fields, maintenance responses, timestamps at season and war boundaries.
