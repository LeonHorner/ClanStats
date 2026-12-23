---
name: quality-check
description: Run the same checks as CI locally and fix their findings before committing or opening a pull request in ClanStats. Use before every commit that is handed over, when CI fails, or when formatting, lint, static-analysis (Error Prone, NullAway, ArchUnit, SonarQube Cloud) or secret-scan findings need to be resolved.
---

# Quality check

CI is the reference; these commands reproduce it locally. Run the parts
affected by the change, and everything before marking a pull request ready.

## Backend (`backend/`)

| Step | Command | Fix |
|---|---|---|
| Formatting | `./gradlew spotlessCheck` | `./gradlew spotlessApply` |
| Compile with Error Prone and NullAway (jOOQ code generation needs Docker), unit tests, architecture rules | `./gradlew test` | Fix the code; see notes below |
| Integration tests (needs Docker) | `./gradlew integrationTest` | – |
| Minimum coverage of unit and integration tests | `./gradlew jacocoTestCoverageVerification` | Add tests for the uncovered code (report in `build/reports/jacoco/test/html`); never lower the minimum |
| Mutation tests of the unit tests | `./gradlew pitest` | Add or sharpen tests for surviving mutants (report in `build/reports/pitest/`) |
| Everything | `./gradlew build` | – |

- Compiler warnings fail the build (`-Werror`). Do not suppress a warning
  without a comment explaining why the code is correct.
- NullAway findings mean a possible null dereference: add a null check, make
  the value non-null by construction, or annotate with `@Nullable` where null
  is a valid state.
- ArchUnit failures describe a broken architecture rule; change the code, not
  the rule. Changing a rule needs a reason in the pull request.

## Frontend (`frontend/`)

| Step | Command | Fix |
|---|---|---|
| Install | `npm ci` | – |
| Generated API types | `npm run api:check` | `npm run api:types` after the OpenAPI contract changed |
| Lint | `npm run lint` | `npx ng lint --fix` for auto-fixable rules |
| Formatting | `npm run format:check` | `npx prettier --write .` |
| Unit tests with minimum coverage (`coverageThresholds` in `angular.json`) | `npm run test:ci` | Add tests for the uncovered code (report in `coverage/frontend`); never lower the minimum |
| Production build with bundle budget and translations | `npm run build` | Reduce bundle size; never raise the budget without a reason in the pull request. A missing translation: add the unit to `src/locale/messages.de.xlf` |
| End-to-end tests with WCAG 2.2 AA checks (after `npm run build`) | `npm run e2e` | Open `reports/e2e` in CI or rerun one test with `npx playwright test --config e2e/playwright.config.ts -g "<name>"`; fix the page, not the axe rule |
| Mutation tests (report only) | `npm run test:mutation` | Add tests for surviving mutants in new logic, or state the reason in the pull request |

## Monitoring (`deploy/monitoring/`)

| Step | Command | Fix |
|---|---|---|
| Alert rules and their tests ([promtool](https://prometheus.io/docs/prometheus/latest/command-line/promtool/), version in `ci.yml`) | `promtool check rules deploy/monitoring/prometheus/alerts.yml && promtool test rules deploy/monitoring/prometheus/alerts.test.yml` | Change a rule and its test together |
| Dashboard | `jq empty deploy/monitoring/grafana/clanstats.json` | – |

## Agent skills

| Step | Command | Fix |
|---|---|---|
| Claude Code skill pointers | `node tools/sync-claude-skills.mjs --check` | `node tools/sync-claude-skills.mjs` |

## Release tools (`tools/release/`)

| Step | Command | Fix |
|---|---|---|
| Release approval and beta numbering | `npm test --prefix tools/release` | – |

## Security findings

- **Dependency review** fails when a pull request adds a dependency with a high
  or critical vulnerability or an AGPL-incompatible license: choose a patched
  version or another dependency. Never add the package to an allow list
  without maintainer approval.
- **CodeQL** alerts appear on the pull request. Fix the code; dismissing an
  alert as a false positive needs a reason in the pull request.

## SonarQube Cloud

The CI job "SonarQube Cloud" fails when the quality gate on new code fails,
which blocks merging; the comment on the pull request links to the findings.
It does not run on pull requests from forks or Dependabot, so their findings
appear on `main` after merging and are fixed first, like any red CI on `main`.
Settings are in `sonar-project.properties`.

- **Bugs, vulnerabilities and code smells:** each finding names a rule and
  explains it. Fix the code. Mark a finding as a false positive or "accept"
  only with a reason in the pull request, and only for a rule that is wrong
  about this code.
- **Security hotspots:** code that needs a human look, not necessarily a
  problem. Check it, then mark it "safe" with the reason or fix it. The gate
  fails while a hotspot on new code is unreviewed.
- **Coverage on new code** below 80 %: add tests for the new lines following
  the [testing skill](../testing/SKILL.md). Coverage counts backend unit and
  integration tests and frontend unit tests, not end-to-end tests. Do not add
  coverage exclusions to pass the gate.
- **Duplication** above 3 %: extract the shared code, unless the copies are
  meant to change independently; then say so in the pull request.

## Secrets

CI scans the full Git history with gitleaks. Never commit credentials, API
keys, tokens, `.env` files, database dumps or real player data. If a secret was
committed, stop and report it: it must be revoked, and removing it from history
needs maintainer action.

## Rules

- Never claim a check passed without running it. If a check cannot run locally
  (for example no Docker), say so and rely on CI.
- Never disable, skip or weaken a check, test or rule to get a green build.
- Never raise thresholds or budgets, or add suppressions, as a side effect of
  another change.
