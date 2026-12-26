# Design system

The look and the interaction patterns of the ClanStats frontend. The tokens live in
`frontend/src/styles/_tokens.scss`, the shared classes in `_components.scss` and `_layout.scss`,
and the components in `frontend/src/app/ui/`. Use them; do not add colors, sizes or one-off
components to pages. The [ux-design skill](../../.agents/skills/ux-design/SKILL.md) holds the
usability and accessibility rules, the [frontend-feature skill](../../.agents/skills/frontend-feature/SKILL.md)
the technical conventions.

The direction was agreed on with clickable prototypes for phone and desktop before the first page
was built (see the decision of 2026-12-15 in [architecture](../architecture.md#decisions)).

## Style

Clean and modern, with a nod to the game: rounded cards, a display font for headings and numbers,
"game buttons" with a darker bottom edge, gold progress bars and stars. No game graphics, no
gradients, no decoration without meaning. The one exception is the scene of the start page.

## Logo and scene

The logo is a blue war banner with three rising gold bars. The painting is the app icon and stands
in the navigation, there by night in the dark theme; browser tabs show a simplified drawing (`public/favicon.svg`). The sources are
in `frontend/brand/`, `npm run icons` writes all sizes.

The start page opens with the banner in a valley with a castle (`frontend/src/styles/_start.scss`).
It is day there from 7 am to 7 pm on the visitor's clock and night otherwise; visitors can let it
follow the theme instead, day in the light and night in the dark one. The hills below the picture
lead over to the background of the page, in their own colors for each of the four mixes. The scene
is lower for returning visitors, so that their clans stay in view. Text on it is white on
`--scene-ink`. The scene is decorative and stays on the start page; all other pages show data on
plain surfaces.

The pictures were made for ClanStats with an image generator. They must not show characters,
buildings or logos of the game.

## Themes

| Theme | Name | Use |
|---|---|---|
| Light | Clean Arena | Default when the system is light |
| Dark | Night Raid | Default when the system is dark |

Visitors choose Light, Dark or System (default) in the settings, which show each as a small page.
The choice is stored in the browser only.

## Color roles

Colors have one meaning each, in both themes:

| Role | Tokens | Used for |
|---|---|---|
| Action | `--accent`, `--on-accent`, `--accent-edge` | Buttons, links, the current navigation item, selected options. Blue in both themes |
| Progress and rewards | `--gold`, `--on-gold`, `--star` | Progress bars, chart bars, stars, rewards. Never for actions |
| Status | `--ok`, `--warn`, `--bad`, `--info` and their `-bg` | Pills: reached or won, running, missed or lost, neutral hints |
| Surfaces | `--bg`, `--surface`, `--surface-2`, `--header`, `--border`, `--track` | Page, cards, hover, header and bars, lines, empty bar tracks |
| Text | `--text`, `--muted` | Body text, secondary text |

Every text and background pair meets WCAG 2.2 AA (4.5:1); form field borders and focus rings meet
3:1. A status is always written out; its color only supports the text.

## Typography

| Use | Font | Size |
|---|---|---|
| Page title (`.h1`) | Lilita One | 32 px |
| Section title (`.h2`) | Lilita One | 20 px |
| Product name on the start page (`--text-hero`) | Lilita One | 44 px |
| Key numbers (`.number-lg`, `.number`) | Lilita One | 34 px, 18 px |
| Body | Inter | 16 px |
| Secondary (`.meta`) | Inter | 13 px |
| Labels, pills (`.kpi-label`, `.row-sub`) | Inter | 12 px, the minimum |

Lilita One is for headings, numbers and buttons only. Numbers use the locale's thousands separator
(`1.000` in German, `1,000` in English). Both fonts are served by the application itself.

## Spacing and shape

A 4 px scale (`--space-1` to `--space-10`). Cards have 16 px padding on phones; page padding is
16 px on phones and 32 to 40 px on desktops. Radii: 10 px for small elements, 12 px for buttons
and fields, 16 px (light) or 14 px (dark) for cards, round for pills. Touch targets are at least
44 px high.

## Layout

- **Phone (below 960 px):** a top bar with the product name and a settings button, the page, and a
  tab bar with five clan destinations: Overview, Clan Games, War, Donations, Members. War switches
  between clan war, Clan War League and Raid Weekend with a segmented control.
- **Desktop (from 960 px):** a sidebar with the clan destinations, where clan war, Clan War League
  and Raid Weekends are separate entries, and the settings button at the bottom. Pages use the width:
  summaries as a full-width strip on top, tables at full width or side by side, never a narrow
  column next to empty space.
- **Start page:** it has no clan navigation, so every screen shows the top bar instead of the
  sidebar, and the page is centered. A first visit shows the logo, the search and the clans. A
  returning visitor sees the visited clans with their latest values, the last searches and the
  other clans; three visited clans and searches are shown until the visitor asks for all. Each of
  the two lists has its own button that clears it. Known search results stay visible until the next
  ones have loaded.
  At the top only the settings button stands on the scene. Once the large name is scrolled away, the
  top bar fades in with the name.
- **Settings:** design, language and, on the start page only, its scene, in one panel over the page
  that moves nothing: a sheet from the lower edge on phones, a popup at its button on desktops.
  Escape, the close button, a click next to it or moving on with the keyboard closes it.
  Switching the language fades to the translated page (not with reduced motion), which keeps the
  settings open and stays at the same place.
- **Notice of a new version:** floats at the lower edge, on phones above the tab bar, and rests
  below the footer at the end of the page.
- **Status bar of phones:** has the color of the sky while the scene is at the top (`--scene-sky`).
- The footer names the running version, links the source code (AGPL) and states that ClanStats is
  unofficial fan content.

## Patterns

- **Earlier periods everywhere.** Every view of a period (Clan Games event, war, league season,
  Raid Weekend, donation month) has the period switcher: the period as heading, its state below,
  arrows to the earlier and later period. Each period has its own URL.
- **Clan Games status.** A member's status is "reached" once the points reach the target, "in
  progress" while the event runs and "missed" only after it ended. A member who joined during the
  event gets a hint with the day of joining and the time that was left then, not a status of its
  own. Clan Games views show no Town Hall level: the target does not depend on it unless the
  installation configures Town Hall rules.
- **Wars.** The period switcher names the phase of a war or, once it ended, its result. Below it the
  clan and its opponent face each other, each with stars and destruction on its own side. Every
  attack shows its stars and destruction; an unused attack is "open" while the war runs and
  "missed" after it ended.
- **Lists and tables.** Phones show lists with a rank square, the name, one line of detail and a
  pill or number on the right; desktops show tables with more columns. A player's name always
  links to the player's page.
- **Searching never moves the page.** The class `searching` keeps a page tall enough while there are
  fewer results, so that the search field stays in place.
- **Search.** One field finds clans and players by name or tag. The results replace the page below
  the field while typing, grouped into clans and players, with the matching part underlined.
- **States.** Loading shows skeleton lines, failures an error with "Try again", empty results a
  sentence that explains why and what to do.
- **Charts.** A few periods (days of an event, weeks of a month) are simple gold bars with the
  values written above and repeated in a hidden table. Long histories use Apache ECharts.

## Not used

Supercell's game graphics and fonts are not part of the repository. ClanStats is fan content under
Supercell's Fan Content Policy and says so in the footer.
