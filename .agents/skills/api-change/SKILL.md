---
name: api-change
description: Conventions for the ClanStats HTTP API under /api/v1 - endpoints, DTOs, RFC 9457 problem details, pagination, timestamps, ETags - and the workflow for changing it - regenerating the committed OpenAPI contract, avoiding breaking changes (oasdiff) and updating the frontend types. Use whenever adding or changing an endpoint, a response or request type, or an error response.
---

# Changing the HTTP API

The API is versioned under `/api/v1`. The committed contract `api/openapi.json`
is the source of truth for clients; CI fails when it differs from the code and
when a pull request breaks it.

## Conventions

- **Module:** controllers live in the `api` module
  (`app.clanstats.api.internal`). They read data through the public
  interfaces of the other modules, never through their tables.
- **DTOs only:** responses are Java records in `ApiResponses`, never jOOQ
  records or module read models. Field names are `camelCase` and stable.
  Components without `@Nullable` are required in the contract; components
  with `@Nullable` may be `null` (`SchemaNullability`). Mark a field
  `@Nullable` only if absence is a real state.
- **Read models:** modules expose read access through public query interfaces
  (`ClanQueries`, `ClanGamesQueries`, `WarQueries`); controllers map their
  views to responses (`ApiMapping`).
- **Identifiers:** players and clans are addressed by tag. Accept input with
  or without `#` in any case through `ApiParameters.tag`; return tags in
  normalized form (`#2PQ0LY`). Never expose database ids.
- **Timestamps:** `Instant`, serialized as ISO 8601 in UTC
  (`2026-12-13T12:00:00Z`).
- **Errors:** throw `NotFoundException` (404) or `BadRequestException` (400);
  `ApiExceptionHandler` turns every error into an RFC 9457 problem detail
  (`application/problem+json`) with the request's `correlationId`.
  Unexpected errors become a 500 problem without internal details. Never build
  error bodies by hand.
- **Lists:** lists that can grow use `Page<T>` (`items`, `nextCursor`) with the
  query parameters `limit` (1–100, default 20, `Paging.limit`) and `cursor`
  (opaque, `Paging.cursor` / `Paging.key`). Cursors encode the sort key of the
  last item (keyset pagination); never use offsets. Small bounded lists, such
  as the members of one clan (at most 50), are returned as plain arrays.
- **Caching:** every successful `/api/v1` response carries an `ETag`, and
  `If-None-Match` is answered with 304 automatically. Set `Cache-Control` per
  endpoint according to how often its data changes.
- **Documentation:** describe operations, parameters and fields with OpenAPI
  annotations (`@Operation`, `@Parameter`, `@Schema`) where the name is not
  self-explanatory.

## Compatibility

Within v1 only additive changes are allowed: new endpoints, new optional
parameters, new response fields. Removing or renaming an endpoint, parameter or
field, making a parameter required, or changing a type or meaning is breaking.
A breaking change needs a new major path (`/api/v2`) that runs in parallel
during a transition; discuss it in an issue first.

## Workflow

1. Write an integration test with `MockMvcTester` for the endpoint first
   (status, body, problem details for invalid input and unknown resources).
2. Implement the controller and DTOs.
3. Regenerate the contract and review the diff:

   ```bash
   cd backend
   UPDATE_OPENAPI=true ./gradlew integrationTest --tests '*OpenApiContractIT'
   git diff ../api/openapi.json
   ```

4. Check compatibility locally (CI runs the same check against the target
   branch):

   ```bash
   git show origin/main:api/openapi.json > /tmp/base-openapi.json
   oasdiff breaking /tmp/base-openapi.json ../api/openapi.json --fail-on ERR
   ```

5. Regenerate the frontend types from the contract once the frontend consumes
   it, and commit contract, code and types in the same pull request.
6. Update `docs/architecture.md` if a convention changes.
