---
name: ux-design
description: Usability, accessibility and interaction design rules for building ClanStats frontend pages and components - user goals, feedback, consistency, error handling, layout, design tokens, WCAG 2.2 AA and the ban on deceptive design. Use whenever creating or changing anything users see or interact with in the frontend.
---

# UX design

ClanStats serves players who want quick answers about their clan, mostly on a
phone and often in between other things. Design for their goals, not for the
data model. The users, their goals and the top tasks are described in
[`docs/ux/users-and-tasks.md`](../../../docs/ux/users-and-tasks.md); every page
must support at least one of those tasks.

## Values first

ClanStats exists to help players, not to maximize engagement. Every interface
decision respects users' time, attention, autonomy and privacy.

**Deceptive design is forbidden.** Do not use, even if a requirement seems to
ask for it:

- false urgency or scarcity, confirmshaming, nagging or repeated prompts,
- hidden information, pre-selected options that benefit the operator,
  disguised advertising,
- obstruction: making cancel, close, opt-out or delete harder than the
  opposite action,
- interface interference: visual tricks that steer users to an option.

Generated interface code is known to contain such patterns without being asked
for them (Chen et al., CHI '26), so review generated markup for them
explicitly.

## Interaction principles

These follow Don Norman's design principles and Jakob Nielsen's usability
heuristics.

- **Visibility of system status.** Every action gives feedback. Respond
  within 0.1 s where possible; show a loading indicator for anything above
  about 1 s and progress for long operations. Never show a blank page: use
  skeletons for loading, explicit empty states and error states. Show when
  statistics were last updated.
- **Speak the players' language.** Use the game's terms (Clan Games, war,
  attacks, stars, Clan War League) and the terms in `users-and-tasks.md`;
  never database or API terms, codes or tags without context.
- **Recognition rather than recall.** Show names together with tags, offer
  search with suggestions instead of typing exact tags, keep filters and
  selected season visible.
- **Consistency and standards.** Same word, icon, color and placement for the
  same meaning across all pages. Reuse existing components before creating new
  ones. Follow web and platform conventions (links look like links, primary
  action on the same side everywhere).
- **Discoverability, affordances and signifiers.** Interactive elements look
  interactive; non-interactive elements do not. Labels beat icons alone.
- **Mapping.** Controls sit next to what they affect; sort and filter controls
  act on the table they belong to.
- **Constraints and error prevention.** Prevent invalid input (validated
  fields, disabled actions with an explanation) rather than reporting it
  afterwards.
- **Error messages** say in plain language what happened and what the user
  can do, never only a status code.
- **User control.** Every state can be left: back navigation works, filters
  can be reset, URLs reflect the current view so it can be shared and
  restored.
- **Minimalist design.** Show what the task needs first; details on demand.
  Every extra element competes for attention.
- **Visual grouping.** Use proximity, similarity and common regions (cards,
  table sections) to show what belongs together, rather than extra lines and
  colors. Keep chunks small: highlight the few numbers that answer the task.

## Layout and visual system

- Mobile first; layouts adapt from small phones to desktop. Primary actions
  are within thumb reach on phones.
- Desktop uses the space instead of stretching the phone layout: more table
  columns, related panels and charts side by side, comparisons across seasons
  in one view.
- Use design tokens for color, spacing, typography, radius and elevation;
  never hard-coded values. Spacing follows a 4 px scale. The design system,
  its color roles and the agreed patterns are described in
  [`docs/ux/design.md`](../../../docs/ux/design.md).
- Body text at least 16 px on mobile; no text below 12 px.
- Components implement all states: default, hover, focus, active, disabled,
  loading, empty and error.
- Charts: label axes and units, explain what is shown in text, do not rely on
  color alone, and offer the underlying numbers.

## Accessibility (WCAG 2.2 level AA)

Accessibility is a requirement, not an enhancement.

- Semantic HTML first: headings in order, landmarks, lists, tables with
  headers, buttons for actions and links for navigation.
- Everything works with the keyboard; focus is always visible and never
  trapped; focus order follows the visual order.
- Text contrast at least 4.5:1 (3:1 for large text and for UI components and
  focus indicators).
- Every image and icon has a text alternative or is marked decorative; form
  fields have visible labels; errors are announced and linked to their field.
- Information is never conveyed by color alone.
- Respect `prefers-reduced-motion` and `prefers-color-scheme`; content
  reflows at 320 px width and 200 % zoom without loss.
- Targets are at least 24 × 24 CSS px.
- Language changes are marked up (`lang`) for both German and English.

Automated checks (axe-core in end-to-end tests, template accessibility lint
rules) must pass, but they do not prove accessibility; also check keyboard use
manually for new interactions.

## Before finishing

- Walk through the affected top tasks as a first-time user and fix anything
  that requires knowledge the interface does not provide.
- Check the change against the principles above and list deliberate
  deviations in the pull request.
- For larger changes, run the [usability-review skill](../usability-review/SKILL.md).

## Sources

- Don Norman, *The Design of Everyday Things*, revised edition, 2013.
- Jakob Nielsen, *10 Usability Heuristics for User Interface Design*, and
  *Response Times: The 3 Important Limits*, Nielsen Norman Group.
- W3C, *Web Content Accessibility Guidelines (WCAG) 2.2*.
- Directive (EU) 2019/882 (European Accessibility Act); Regulation (EU)
  2022/2065 (Digital Services Act), Article 25.
- deceptive.design, types of deceptive patterns.
- Z. Chen et al., *Deception at Scale: Deceptive Designs in 1K LLM-Generated
  Ecommerce Components*, CHI '26 (arXiv:2502.13499).
