---
name: testing
description: Rules and patterns for writing and reviewing automated tests in ClanStats (backend JUnit, frontend Vitest and Playwright). Use whenever adding or changing behavior, writing or fixing tests, choosing test cases, replacing collaborators with test doubles, or reviewing test quality.
---

# Testing

Every behavior change comes with tests in the same pull request. Test code is
production-quality code: it is read far more often than it is written, and a
neglected test suite ends up silenced and abandoned.

## Choose the right level

| Level | Location | Scope | Runs |
|---|---|---|---|
| Unit | `backend/src/test`, `frontend/src/**/*.spec.ts` | One unit in isolation; no Spring context, database, network, file system or real time | every push, seconds |
| Integration | `backend/src/integrationTest` | Units together with Spring, PostgreSQL (Testcontainers) and HTTP | every pull request |
| End-to-end | Playwright (staging) | The deployed system through the browser | after deployment to staging |

Prefer the lowest level that can verify the behavior. Most tests are unit
tests; integration tests cover wiring, SQL, migrations and HTTP mapping; a few
end-to-end tests cover critical user journeys. The backend build enforces the
split: unit tests cannot depend on Spring test support or Testcontainers.

## FIRST

- **Fast:** a unit test finishes in milliseconds. The backend build reports unit
  tests slower than 500 ms; make them faster or move them to integration tests.
- **Independent:** tests run in random order (and backend unit tests in
  parallel). A test must never be influenced by another test, before or
  after it: each test starts from a known state that it sets up itself and
  never relies on what other tests left behind or cleaned up. Nothing runs in
  the background of a test that the test does not drive itself.
- **Repeatable:** same result on every machine and at every time.
  - Never read the current time directly. Production code receives a
    `java.time.Clock`; tests pass `Clock.fixed(...)`. An architecture test
    rejects `Instant.now()`, `LocalDate.now()` and similar calls.
  - Integration tests always run with a `MutableClock` from the shared setup,
    reset before each test; a test whose result depends on "now" sets the time
    it needs. Fixed dates in test data are never compared with the real clock.
  - No network access to the Clash of Clans API; use synthetic responses.
  - No `Thread.sleep` and no waiting. Test synchronously: HTTP through
    `MockMvcTester`, which runs filters in the test thread, processing by
    calling the processor directly, and the collector through
    `Collector.runDueJobs()`. Event listeners between modules run
    synchronously in integration tests.
  - Nothing runs in the background of an integration test: no collector
    workers and no scheduled tasks. The shared setup empties the database
    before every test, so tests never clean up after themselves.
  - Random values only with a fixed seed.
- **Self-validating:** a test passes or fails through assertions, never through
  log output that someone has to read.
- **Timely:** write tests together with the code (test-first where practical).
  Hard-to-test code is a design problem; fix the design instead of the test.

A failing or flaky test is a defect. Never disable, skip, retry-until-green or
weaken a test to make CI pass; fix the cause or report it.

## Structure: Arrange, Act, Assert

Each test checks one behavior in three visible steps: arrange the unit and its
inputs, act once, assert the outcome. Several assertions are fine when they
describe the same outcome; group them so all are reported (`assertAll`,
AssertJ `SoftAssertions`). Do not test several scenarios in one test.

## Naming

The name states what is tested, under which condition, and the expected
result, so a failure is understandable from the test report alone:

- Java: `seasonPoints_whenFirstObservation_returnsZero()`; use `@Nested` classes
  with `@DisplayName` for larger groups.
- TypeScript: `describe('SeasonService')` → `it('returns zero points for a player seen for the first time')`.

## Selecting test cases

1. **Equivalence partitioning:** split the input space into classes that are
   processed the same way and test one representative per class, including
   invalid classes.
2. **Boundary value analysis:** defects cluster at boundaries; test the values
   on both sides of each boundary.

Examples in this domain: the per-season Clan Games point cap (cap − 1, cap,
cap + 1), season start and end instants, war preparation → battle day → ended
transitions, empty versus full clans, missing optional API fields.

Use parameterized tests (`@ParameterizedTest`, `it.each`) for tables of
representatives and boundaries.

## Mutation testing

Coverage only shows which code ran. Mutation testing (PIT, `./gradlew pitest`)
injects small faults such as `>` instead of `>=` and checks that a test fails.
A surviving mutant in domain logic usually means a missing boundary test. CI
publishes the report; inspect it for new code.

## Readability over reuse (DAMP over DRY)

Tests are not protected by other tests, so they must be obvious. Prefer
descriptive, slightly repetitive test code over clever helpers. Extract test
data builders and fixtures (`aPlayer().withTag("#ABC").build()`) for
construction noise, but keep the values that matter to the test visible in the
test itself.

## Test doubles

Use a real collaborator when it is fast and deterministic. Otherwise choose the
simplest double that works and prefer state verification over interaction
verification. Details and pitfalls: [test doubles](references/test-doubles.md).

## Test smells to avoid

Obscure tests, conditional logic in tests, duplicated setup that hides intent,
test-only code paths in production, assertion roulette, erratic (flaky) tests,
fragile tests coupled to implementation details, tests that need manual steps
or debugging to interpret, and slow tests.

## Stack-specific guidance

- [Backend (Java, JUnit, Testcontainers)](references/backend.md)
- [Frontend (Angular, Vitest, Playwright)](references/frontend.md)

## Before finishing

Run the checks listed in the [quality-check skill](../quality-check/SKILL.md)
and report which tests were added and what they cover.

Further reading: R. C. Martin, *Clean Code* (FIRST); G. Meszaros, *xUnit Test
Patterns* (test doubles and smells); A. Tarlinder, *Developer Testing*.
