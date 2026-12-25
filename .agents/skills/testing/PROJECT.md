# Testing in ClanStats

| Level | Location | Scope | Runs |
|---|---|---|---|
| Unit | `backend/src/test`, `frontend/src/**/*.spec.ts` | One unit in isolation; no Spring context, database, network, file system or real time | every push, seconds |
| Integration | `backend/src/integrationTest` | Units together with Spring, PostgreSQL (Testcontainers) and HTTP | every pull request |
| End-to-end | Playwright (staging) | The deployed system through the browser | after deployment to staging |

Most tests are unit tests. Integration tests cover wiring, SQL, migrations and HTTP mapping, and a few end-to-end tests cover critical journeys. The backend build enforces the split and reports unit tests slower than 500 ms.

## Typical cases

The per-season Clan Games point cap (cap − 1, cap, cap + 1), season start and end instants, war preparation → battle day → ended transitions, empty versus full clans, missing optional API fields. Use `@ParameterizedTest` and `it.each` for tables.

## Deterministic tests

- Tests run in random order, backend unit tests also in parallel.
- Production code receives a `java.time.Clock`; tests pass `Clock.fixed(...)`. An architecture test rejects `Instant.now()`, `LocalDate.now()` and similar calls.
- Integration tests run with a `MutableClock` from the shared setup, reset before each test. A test whose result depends on "now" sets the time it needs. Never compare fixed dates in test data with the real clock.
- Test synchronously: HTTP through `MockMvcTester`, processing by calling the processor directly, the collector through `Collector.runDueJobs()`. Event listeners between modules run synchronously in integration tests.
- Nothing runs in the background of an integration test: no collector workers and no scheduled tasks. The shared setup empties the database before every test.
- No network access to the Clash of Clans API; use synthetic responses.

## Naming and assertions

- Java: `seasonPoints_whenFirstObservation_returnsZero()`; `@Nested` classes with `@DisplayName` for larger groups. Group assertions with `assertAll` or AssertJ `SoftAssertions`.
- TypeScript: `describe('SeasonService')` → `it('returns zero points for a player seen for the first time')`.
- Use builders such as `aPlayer().withTag("#ABC").build()` for construction noise.

## More

- Mutation testing: `./gradlew pitest`, `npm run test:mutation`. CI publishes the report; inspect it for new code.
- [Backend (Java, JUnit, Testcontainers)](references/backend.md), [frontend (Angular, Vitest, Playwright)](references/frontend.md) and [test doubles](references/test-doubles.md).
- Commands: [quality-check skill](../quality-check/SKILL.md).
