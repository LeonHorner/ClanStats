# Test doubles

A test double replaces a collaborator of the unit under test. Use one only when
the real collaborator is slow, non-deterministic, has side effects or is not
available. Many doubles in one test indicate a design with too much coupling.

## Kinds

| Kind | Behavior | Typical use |
|---|---|---|
| Dummy | Fills a parameter, never used | Required constructor argument irrelevant to the test |
| Stub | Returns predefined answers | Provide indirect input, e.g. a repository returning a fixed player |
| Spy | Stub that also records calls | Check an indirect output that has no observable state |
| Fake | Simplified working implementation | In-memory repository, fake Clash of Clans client serving fixture files |
| Mock | Pre-programmed expectations about calls | Verify an interaction that is the actual purpose of the unit |

## Rules

- **Prefer state verification.** Assert on results and resulting state.
  Interaction verification (`verify(...)`) couples the test to *how* the code
  works and breaks on harmless refactorings. Verify interactions only when the
  interaction itself is the behavior (for example "a war-end job is scheduled").
- **Do not over-verify.** No `verifyNoMoreInteractions` by default and no exact
  call counts unless they matter.
- **Do not mock types you do not own** (HTTP clients, jOOQ `DSLContext`,
  Spring internals, `Clock`). Wrap them behind a small interface owned by
  ClanStats and double that interface, or use the real thing: `Clock.fixed`,
  PostgreSQL via Testcontainers.
- **No mocks returning mocks.** Transitive mocking points to a design problem
  (law of Demeter).
- **No unnecessary stubs.** Mockito strict stubs report unused stubbings; do not
  silence them with `lenient()` without a reason.
- **Keep doubles simple.** A stub with complex callback logic needs its own
  tests; replace it with a fake.

## ClanStats conventions

- The Clash of Clans API is accessed through a ClanStats-owned client
  interface. Unit tests use a fake implementation that serves synthetic JSON
  fixtures from `src/test/resources/coc/`. Fixtures use invented tags and
  names, never real player data.
- Time is always a `Clock`; never mock it, pass `Clock.fixed(...)` or a mutable
  test clock.
- Repositories are tested against PostgreSQL in integration tests; services
  that use them are unit-tested with fakes or stubs of ClanStats-owned
  repository interfaces.
- Mockito is available for unit tests (`mockito-junit-jupiter`). Use
  `@ExtendWith(MockitoExtension.class)` and constructor injection of the unit
  under test.
