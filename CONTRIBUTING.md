# Contributing

Bug reports and feature requests are welcome through
[GitHub Issues](https://github.com/LeonHorner/ClanStats/issues). Report security
vulnerabilities privately as described in the [security policy](SECURITY.md).

Pull requests are welcome for issues that maintainers have accepted. Comment on
the issue before starting larger work so the approach can be agreed first.

## Workflow

1. Create a branch from `main`, for example `feat/clan-war-history` or
   `fix/123-season-rollover`.
2. Make a focused change with tests and updated documentation.
3. Open a pull request with an English
   [Conventional Commit](https://www.conventionalcommits.org/) title, such as
   `feat(frontend): add clan war history`. The title becomes the squash commit
   and the release-note entry.
4. Reference related issues in the description; `Closes #123` closes an issue
   on merge.
5. The `ci` and `pr-title` checks must pass and all review conversations must be
   resolved. Pull requests are squash-merged.

Local setup and commands are described in [development](docs/development.md).

By contributing, contributors agree that their contributions are licensed under
the [AGPL-3.0](LICENSE).
