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
| [agent/](agent) | Pull-based deployment agent with its unit tests and end-to-end test |
| [coolify/](coolify/README.md) | The same environment on a server managed with Coolify, without a host of its own |
| [provisioning/](provisioning/README.md) | Ansible playbook that sets up a host |
| [backup/](backup/clanstats-backup) | Backups (WAL archive, base backups, off-site copy with restic), restore and a backup on demand; see [operations](../docs/operations.md#backups) |
| [monitoring/](monitoring/README.md) | Prometheus alert rules and a Grafana dashboard |

## Setting up a host

Hosts are set up with the [provisioning playbook](provisioning/README.md). It
installs Docker, the firewall, automatic security updates, the deploy user, the
Compose stack and the deployment agent. Afterwards, on the host:

1. Create `/srv/clanstats/environment/clanstats.env` from
   `clanstats.env.example` (mode `600`, owned by `clanstats-deploy`) and put the
   legal documents into `/srv/clanstats/environment/legal/` (see the
   [legal templates](../docs/legal/README.md)).
2. Create a fine-grained personal access token for this repository only, with
   the repository permissions **Deployments: read and write** and **Contents:
   read** (to check that a commit is on `main`). Pass it to the playbook as
   `clanstats_github_token`. Use one token per host and renew it before it
   expires.
3. If the container images are private, log in once as the deploy user:
   `sudo -u clanstats-deploy docker login ghcr.io` with a token that may read
   packages.
4. Run the playbook again: the agent starts and carries out the next
   deployment. It logs to the journal: `journalctl -u clanstats-deploy`.
5. Point the upstream reverse proxy at `CLANSTATS_HTTP_BIND` and Prometheus at
   `CLANSTATS_METRICS_BIND` (see [monitoring](monitoring/README.md)); both
   must listen on an address the proxy and the monitoring can reach, and the
   firewall admits only them.

Use separate Clash of Clans API keys and database passwords for staging and
production. Code merged into `main` runs on staging with staging's settings.
