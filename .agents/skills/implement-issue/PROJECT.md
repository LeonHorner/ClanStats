# Implementing issues in ClanStats

- **Read:** the skills table in [AGENTS.md](../../../AGENTS.md#skills) for the affected area, and the relevant parts of `docs/architecture.md`.
- **Branch:** `<type>/<issue>-<short-description>`, for example `feat/9-clan-games-baseline`.
- **Test-first is required** for domain logic: Clan Games and war processing, scheduling, rate limiting and statistics. It is recommended for repositories, SQL and HTTP endpoints; start those with an integration test.
- **Refactor:** split methods whose cyclomatic complexity exceeds 10.

Additional self-review:

- [ ] No surviving mutants in new domain logic, or a stated reason for each.
- [ ] Single responsibility, dependencies injected through constructors, current time only from `Clock`, no `@Nullable` without a reason.
- [ ] The [quality-check skill](../quality-check/SKILL.md) passes.
