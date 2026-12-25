# UX design in ClanStats

ClanStats serves players who want quick answers about their clan, mostly on a phone and often in between other things. The users, their goals and the top tasks are described in [`docs/ux/users-and-tasks.md`](../../../docs/ux/users-and-tasks.md), the design system, its color roles and the agreed patterns in [`docs/ux/design.md`](../../../docs/ux/design.md).

- **Language:** the game's terms (Clan Games, war, attacks, stars, Clan War League), never API terms, codes or tags without context.
- **Status:** show when statistics were last updated. Use skeletons for loading.
- **Recognition:** show names together with tags, offer search with suggestions instead of typing exact tags, keep filters and the selected season visible.
- **Control:** filters can be reset, back navigation works, and URLs reflect the current view so it can be shared and restored.

## Layout

- Mobile first, with primary actions within thumb reach. Desktop uses the space for more table columns, related panels and comparisons instead of stretching the phone layout.
- Use design tokens for color, spacing, typography, radius and elevation, never hard-coded values. Spacing follows a 4 px scale.
- Body text is at least 16 px on mobile, no text below 12 px.
- Components implement all states: default, hover, focus, active, disabled, loading, empty and error.

## Accessibility on the web

- Semantic HTML first: headings in order, landmarks, lists, tables with headers, buttons for actions and links for navigation. Form fields have visible labels; errors are announced and linked to their field.
- Content reflows at 320 px width and 200 % zoom without loss. Targets are at least 24 × 24 CSS px.
- Respect `prefers-reduced-motion` and `prefers-color-scheme`. Mark up language changes with `lang`.
- axe-core in the end-to-end tests and the template lint rules must pass. Check keyboard use manually for new interactions.
