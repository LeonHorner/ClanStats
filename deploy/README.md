# Deployment

Everything needed to run one ClanStats environment (staging or production) on
a host. Details of a particular installation (host names, network access,
credentials, backup locations) are configured on the hosts and never committed.
See the deployment section of [architecture](../docs/architecture.md#deployment)
and [operations](../docs/operations.md#deploying).

| Path | Content |
|---|---|
| [compose.yaml](compose.yaml) | PostgreSQL, backend, frontend and the internal router |
| [router/nginx.conf](router/nginx.conf) | Routes `/api/` to the backend and everything else to the frontend |
| [clanstats.env.example](clanstats.env.example) | Settings and runtime secrets of an environment |
| [agent/](agent) | Pull-based deployment agent with its systemd units, unit tests and end-to-end test |
| [monitoring/](monitoring/README.md) | Prometheus alert rules and a Grafana dashboard |

## Setting up a host

The host needs Docker with the Compose plugin and Python 3.10 or later. It
builds nothing and holds no source code; the files below are copied from a
release of this repository.

1. Create the user `clanstats-deploy` in the group `docker`. Membership in
   `docker` is equivalent to root on the host; the user exists only to run the
   agent.
2. Create `/srv/clanstats/environment` with `compose.yaml`, `router/nginx.conf`
   and `clanstats.env` (from `clanstats.env.example`, mode `600`, owned by
   `clanstats-deploy`), and the directory `legal/` with the legal documents (see
   [legal templates](../docs/legal/README.md)). Create `/srv/clanstats/backups`.
3. Copy `agent/clanstats_deploy.py` to `/opt/clanstats/agent/` and
   `agent/deploy.env.example` to `/etc/clanstats/deploy.env`; fill it in.
4. Create a fine-grained personal access token for this repository only, with
   the repository permissions **Deployments: read and write** and **Contents:
   read** (to check that a commit is on `main`). Store it in
   `/etc/clanstats/github-token` (mode `600`, owned by `clanstats-deploy`).
   Use one token per host and renew it before it expires.
5. If the container images are private, log in once as `clanstats-deploy`:
   `docker login ghcr.io` with a token that may read packages.
6. Install `agent/clanstats-deploy.service` and `agent/clanstats-deploy.timer`
   in `/etc/systemd/system/` and run
   `systemctl enable --now clanstats-deploy.timer`.
7. Point the upstream reverse proxy at `CLANSTATS_HTTP_BIND` and Prometheus at
   `CLANSTATS_METRICS_BIND` (see [monitoring](monitoring/README.md)).

The first deployment request then starts the environment. The agent logs to
the journal: `journalctl -u clanstats-deploy`.

Use separate Clash of Clans API keys and database passwords for staging and
production. Code merged into `main` runs on staging with staging's settings.
