---
name: frontend-feature
description: Technical conventions for building ClanStats frontend pages and components in Angular - structure, design system usage, German and English translations, accessibility, server-side rendering safety, API access with generated types, logic modules for mutation testing and the bundle budget. Use together with the ux-design skill whenever adding or changing frontend code.
---

# Frontend feature

Read the [ux-design skill](../ux-design/SKILL.md) for what to build and
[`docs/ux/design.md`](../../../docs/ux/design.md) for how it looks. This skill
covers how to build it.

## Structure

| Folder | Holds |
|---|---|
| `src/app/pages/<page>/` | One routed page per folder, loaded lazily from `app.routes.ts` |
| `src/app/ui/` | Reusable presentational components (pill, progress bar, stars, charts, period switcher, states) |
| `src/app/layout/` | The application frame: navigation and settings |
| `src/app/core/` | App-wide services and plain helpers (theme, languages, tags) |
| `src/app/api/` | `schema.d.ts` generated from the OpenAPI contract, and `ApiType` |

- Standalone components with `ChangeDetectionStrategy.OnPush`, signal inputs
  and outputs, `inject()` and the built-in control flow (`@if`, `@for`).
- Put domain rules and calculations into plain functions in a module without
  Angular decorators (for example `clan-games-status.ts`) and test them without
  TestBed, test first. Stryker mutates exactly these modules.
- Keep component styles small (budget 4 kB); shared looks belong in
  `src/styles/`.

## Design system

- Use the tokens (`var(--accent)`, `var(--space-4)`, …) and shared classes
  (`.card`, `.btn`, `.chip`, `.table`, `.list`, `.row`, `.kpi`) and the `ui/`
  components. Never hard-code colors, font sizes or spacing.
- Blue (`--accent`) only for actions and the current selection; gold only for
  progress, stars and rewards; status colors only in pills together with text.
- Phone and desktop get their own layout where the design asks for it (tab bar
  versus sidebar, lists versus tables); use CSS breakpoints (960 px), not
  JavaScript, so server-rendered pages are right from the start.
- Every period view uses `app-period-switcher` with links, so earlier periods
  are reachable and each period has a URL.

## Translations

- Write texts in English with an `i18n="@@area.key"` attribute, `i18n-<attr>`
  for attributes, or `` $localize`:@@area.key:Text` `` in code. Always give a
  custom id; ids are grouped by area (`nav.`, `clanGames.`, `war.`, …).
- Use ICU expressions for plurals and selections
  (`{count, plural, =1 {1 star} other {{{count}} stars}}`), never string
  concatenation of sentence parts.
- Run `npm run i18n:extract` and add every new or changed unit with a German
  target to `src/locale/messages.de.xlf` in the same change. Use the game's
  German terms from `docs/ux/users-and-tasks.md`.
- Format numbers and dates with Angular's locale-aware pipes or
  `formatNumber`/`formatDate` with `LOCALE_ID`, never by hand.

## Accessibility

- Semantic elements: one `h1` per page, headings in order, `nav` with a label,
  lists, tables with `th scope`, links for navigation (`routerLink`), buttons
  for actions.
- Icons are decorative (`app-icon` sets `aria-hidden`); icon-only controls get
  a visible or `visually-hidden` label or an `aria-label`.
- Charts and colored states always have text: the bar chart repeats its values
  in a hidden table, pills contain the status word.
- The ESLint template accessibility rules must pass; check new interactions
  with the keyboard.

## Server-side rendering

- Never touch `window`, `document`, `localStorage` or timers directly in code
  that runs on the server. Inject `DOCUMENT`, check `isPlatformBrowser`, or use
  `afterNextRender` for browser-only work.
- Set HTTP status codes through `RESPONSE_INIT` (for example 404 for an unknown
  clan or player).
- Server rendering must not depend on visitor-specific state; pages are the
  same for every visitor in v1.0.0.

## API access

- Use `HttpClient` (or `httpResource`) with the generated types:
  `ApiType<'ClanResponse'>`. Do not write response interfaces by hand.
- Tags go into URLs without `#` (`tagPath`, `tagFromPath`); encode path
  parameters.
- Every request has a loading state (`app-skeleton`), an error state
  (`app-error-state` with retry) and, where data can be empty, an explanation.

## Bundle budget

- Pages are lazy routes. Large libraries (Apache ECharts) are imported only in
  the pages that need them, with only the chart types used.
- `npm run build` enforces the budget; never raise it without a reason in the
  pull request.

## Checklist

- [ ] Both languages: texts extracted and translated, numbers formatted by locale.
- [ ] Phone and desktop layouts checked, in light and dark.
- [ ] Loading, error and empty states implemented.
- [ ] Logic in plain modules with tests; component tests through the rendered output.
- [ ] `npm run api:check`, `lint`, `format:check`, `test:ci`, `build` pass.
