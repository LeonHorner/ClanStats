# Frontend testing (Angular)

## Commands

| Command | Purpose |
|---|---|
| `npm test` | Vitest in watch mode while developing |
| `npm run test:ci` | Single run with coverage (`coverage/`), as in CI |
| `npm run test:mutation` | Stryker mutation tests of the logic modules (`reports/mutation/`) |
| `npm run lint` | ESLint with type-aware strict rules and template accessibility rules |

Tests run in random order (`vitest-base.config.mts`).

## Logic modules and components

Domain rules and calculations (status of a Clan Games member, period
navigation, formatting rules) live in plain TypeScript modules without Angular
decorators, next to the component that uses them. Their specs do not use
TestBed, run directly under Vitest and are mutation tested by Stryker
(`stryker.config.mjs` picks such modules and specs automatically). Test-driven
development is mandatory for them, as for backend domain logic. Components and
services are tested through TestBed and their rendered output.

Code that uses `$localize` runs in tests with the English source texts; the
`@angular/localize/init` polyfill is loaded for both kinds of tests.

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
