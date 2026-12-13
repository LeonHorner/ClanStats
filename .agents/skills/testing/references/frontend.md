# Frontend testing (Angular)

## Commands

| Command | Purpose |
|---|---|
| `npm test` | Vitest in watch mode while developing |
| `npm run test:ci` | Single run with coverage (`coverage/`), as in CI |
| `npm run lint` | ESLint with type-aware strict rules and template accessibility rules |

Tests run in random order (`vitest-base.config.mts`).

## Unit and component tests

- Name spec files after the unit: `season.service.ts` → `season.service.spec.ts`.
- Test components through their rendered output and public inputs and outputs,
  not through private fields. Query the DOM by role, label or text that a user
  would see.
- Signals: set inputs with `fixture.componentRef.setInput(...)` and wait with
  `await fixture.whenStable()` before asserting.
- HTTP: use `provideHttpClient()` with `provideHttpClientTesting()` and
  `HttpTestingController`; assert on the request and flush a synthetic
  response. Never call the real API.
- Time-dependent logic receives the current time through an injectable
  abstraction; use Vitest fake timers only for timers, not for business dates.
- Test both supported languages where text formatting or pluralization
  matters.

## Server-side rendering

Code that runs during server rendering must not access browser-only globals
(`window`, `document`, `localStorage`) directly. Test SSR-sensitive services
with the platform set to server where relevant.

## End-to-end tests

Playwright tests cover critical user journeys against a running system
(staging). Keep them few, independent and resilient: use role-based locators,
no fixed waits, and dedicated test clans.
