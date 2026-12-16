# ClanStats

ClanStats tracks Clash of Clans clans over time: Clan Games points per player and
season, Clan War results and attacks, and the history behind them. It runs at
[clanstats.app](https://clanstats.app).

> **Status:** ClanStats is being rebuilt from scratch towards version 1.0.0. The
> [v1.0.0 milestone](https://github.com/LeonHorner/ClanStats/milestone/1) lists
> the remaining work.

## Repository layout

| Path | Content |
|---|---|
| `backend/` | Java 25 / Spring Boot service: data collection, statistics and the HTTP API |
| `frontend/` | Angular web application with server-side rendering |
| `deploy/` | Production deployment configuration |
| `docs/` | Architecture, development, operations and release documentation |

## Documentation

- [Architecture](docs/architecture.md): system design and technology decisions
- [Development](docs/development.md): local setup, tests and day-to-day workflow
- [Operations](docs/operations.md): tasks of the operator of an installation
- [Releasing](docs/releasing.md): versioning and release process
- [Contributing](CONTRIBUTING.md) and [security policy](SECURITY.md)

## License

ClanStats is licensed under the [GNU Affero General Public License v3.0](LICENSE).
Anyone who runs a modified version as a network service must offer its source
code to the service's users.

ClanStats is not affiliated with, endorsed, sponsored, or specifically approved by
Supercell. Clash of Clans is a trademark of Supercell.
