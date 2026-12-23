# ClanStats in Coolify

Runs an environment on a server that is managed with [Coolify](https://coolify.io)
instead of on a host of its own. Do not run the provisioning playbook there: it
changes SSH, the firewall and the updates of the whole server.

Tested with Coolify 4.7.13 and its Traefik proxy. An environment consists of
three resources in one Coolify environment (`staging` or `production`):

| Resource | Content |
|---|---|
| PostgreSQL database | The data and its backups |
| Application `clanstats` ([compose.yaml](compose.yaml)) | Backend and frontend; Coolify's proxy routes to them |
| Application `clanstats-agent` ([agent/compose.yaml](agent/compose.yaml)) | The [deployment agent](../agent/clanstats_deploy_coolify.py), which carries out the deployments requested on GitHub |

Both environments can run on one server, each with its own resources, passwords
and Clash of Clans API keys. They share the server's CPU, memory and disk; the
applications have memory limits (`CLANSTATS_BACKEND_MEMORY`, default `1g`, and
`CLANSTATS_FRONTEND_MEMORY`, default `512m`).

## Setting up an environment

Coolify's API must be enabled (Settings → Advanced). The compose files expect
the default destination network `coolify`.

1. **Database:** add a PostgreSQL database with the image `postgres:19-alpine`
   and the initial database `clanstats`. Do not make it public. Add a backup
   schedule, with an S3 storage in another location: the agent also uses this
   schedule for the backup before each deployment, and refuses to deploy
   without one.
2. **Application:** add a public repository with this repository's URL, branch
   `main`, build pack Docker Compose, base directory `/deploy/coolify` and
   compose location `/compose.yaml`. Do not deploy it yet: the agent sets the
   images.
   - Domains: `https://<host name>:4000` for `frontend` and
     `https://<host name>:8080/api` for `backend`.
   - Advanced → Proxy → Path prefixes: **Keep paths as-is**. With the default,
     the backend receives requests without `/api` and answers with 404.
   - Leave **Connect to predefined network** off. The compose file connects
     only the backend to the shared network.
   - For staging, exclude the domain from search engines (noindex). Coolify's
     HTTP basic authentication has no effect on Docker Compose applications.
   - Environment variables:

     | Variable | Value |
     |---|---|
     | `CLANSTATS_DB_URL` | `jdbc:postgresql://<database UUID>:5432/clanstats` |
     | `CLANSTATS_DB_USER`, `CLANSTATS_DB_PASSWORD` | From the database resource |
     | `CLANSTATS_PUBLIC_HOST` | The host name, without `https://` |
     | `CLANSTATS_COC_API_KEYS`, `CLANSTATS_TRACKED_CLANS`, `CLANSTATS_EXCLUDED_PLAYERS` | As in [clanstats.env.example](../clanstats.env.example) |
     | `CLANSTATS_LEGAL_SOURCE` | Directory on the server with the [legal documents](../../docs/legal/README.md) |

3. **Tokens:** create a fine-grained GitHub token for this repository with
   **Deployments: read and write** and **Contents: read**, and a Coolify API
   token with the permissions `read`, `write` and `deploy`.
4. **Agent:** add the repository a second time, with the base directory
   `/deploy/coolify/agent`, compose location `/compose.yaml` and no domain. Set
   these variables and deploy it:

   | Variable | Value |
   |---|---|
   | `CLANSTATS_ENVIRONMENT` | `staging` or `production` |
   | `CLANSTATS_REPOSITORY` | `<owner>/<name>` of the repository |
   | `CLANSTATS_IMAGE_PREFIX` | `ghcr.io/<owner in lower case>/clanstats-` |
   | `CLANSTATS_ENVIRONMENT_URL` | `https://<host name>` |
   | `CLANSTATS_GITHUB_TOKEN`, `CLANSTATS_COOLIFY_TOKEN` | The tokens |
   | `CLANSTATS_COOLIFY_APPLICATION`, `CLANSTATS_COOLIFY_DATABASE` | The UUIDs of the other two resources |

   The agent must reach the public address for its smoke test. If the server
   cannot reach itself that way, set `CLANSTATS_BASE_URL` to an address where it
   can.

The next deployment (Actions → Deploy) starts ClanStats. The agent's log shows
each step.

## Differences from a host of its own

- **Deployments stop ClanStats briefly.** Coolify pulls the new images first,
  then replaces all containers of the application; the site is unavailable until
  the backend is healthy. The database keeps running.
- **Backups are dumps** made by Coolify. There is no WAL archive, so losing the
  server loses the changes since the last scheduled backup. Restore a dump with
  the import of the database resource.
- **Secrets are visible to both containers.** Coolify passes all variables of an
  application to each of its containers, so the frontend's environment also
  contains the database password and the API keys.
- **The Coolify token is powerful.** Its permissions cover every resource of its
  Coolify team, not only ClanStats. The agent needs no access to Docker.
- **The agent is not updated by a deployment.** Redeploy it in Coolify after a
  change to `deploy/agent/`, but not while it carries out a deployment.
- **Metrics are not reachable from outside** the containers' networks, so the
  [monitoring](../monitoring/README.md) needs a Prometheus on the server.
