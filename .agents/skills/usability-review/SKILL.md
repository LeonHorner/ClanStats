---
name: usability-review
description: Review the ClanStats frontend for usability and accessibility problems without a user study - heuristic evaluation of complete user journeys, cognitive walkthroughs of the top tasks and an accessibility audit, with findings rated by severity and confirmed by a maintainer. Use when asked for a usability or accessibility review, before a release, or after larger frontend changes.
---

# Usability review

A review finds likely problems by inspection instead of by observing users.
Automated reviews produce false positives and miss problems that only appear
across several screens, so the reviewer always works on complete journeys and
every finding stays **potential** until a maintainer confirms it.

## Preparation

1. Read [`docs/ux/users-and-tasks.md`](../../../docs/ux/users-and-tasks.md)
   and pick the top tasks in scope.
2. Run the application with realistic synthetic data (never real player data
   in screenshots committed or posted publicly).
3. Use Playwright to capture each step of each journey at a phone viewport
   (390 × 844) and a desktop viewport (1440 × 900), in German and English
   where wording matters.

## 1. Cognitive walkthrough of the top tasks

For every step of every top task, answer as a first-time user who knows the
game but not ClanStats:

1. Will the user try to achieve the right effect? (Is the goal clear here?)
2. Will the user notice that the correct action is available?
3. Will the user associate the action with the effect they want? (Label,
   icon, placement)
4. Will the user see that progress is being made after the action? (Feedback)

Every "no" is a finding.

## 2. Heuristic evaluation

Go through each journey at least twice: once to understand the flow, once to
inspect each element. Check against Nielsen's ten heuristics:

1. Visibility of system status
2. Match between the system and the real world
3. User control and freedom
4. Consistency and standards
5. Error prevention
6. Recognition rather than recall
7. Flexibility and efficiency of use
8. Aesthetic and minimalist design
9. Help users recognize, diagnose and recover from errors
10. Help and documentation

Also check for deceptive design (see the [ux-design skill](../ux-design/SKILL.md)).

## 3. Accessibility audit

- Run the automated checks (axe-core) on every page and state in scope.
- Complete each top task with the keyboard only; note focus visibility, order
  and traps.
- Spot-check with a screen reader: page title, headings, landmarks, labels,
  announcements of loading and errors.
- Check contrast, zoom to 200 %, 320 px width and reduced motion.
- Reference the WCAG 2.2 success criterion for each finding.

## Severity

Rate each finding from 0 to 4, considering how often it occurs, how much it
hinders users when it occurs, and whether users can overcome it once or are
affected every time:

| Rating | Meaning |
|---|---|
| 0 | Not a usability problem |
| 1 | Cosmetic; fix if time allows |
| 2 | Minor; low priority |
| 3 | Major; must be fixed before release |
| 4 | Catastrophe; blocks release |

## Report

Write the report as a table, one finding per row, sorted by severity:

| # | Journey and step | Finding | Heuristic / WCAG criterion | Severity | Screenshot | Suggested fix |
|---|---|---|---|---|---|---|

- Merge duplicates that appear on several screens into one finding.
- State what was reviewed (tasks, viewports, languages) and what was not.
- Mark every finding as potential; the maintainer confirms or rejects it.
  Confirmed findings of severity 2 or higher become issues; severity 3 and 4
  block the release.

## Sources

- Jakob Nielsen and Rolf Molich, *Heuristic Evaluation of User Interfaces*,
  CHI '90; Jakob Nielsen, *10 Usability Heuristics for User Interface Design*
  and *Severity Ratings for Usability Problems*, Nielsen Norman Group.
- Cathleen Wharton, John Rieman, Clayton Lewis and Peter Polson, *The
  Cognitive Walkthrough Method: A Practitioner's Guide*, in *Usability
  Inspection Methods*, Wiley, 1994.
- W3C, *Web Content Accessibility Guidelines (WCAG) 2.2*.
