---
name: operations
description: Generic procedures for running a ClanStats installation - deploying to staging and production through the Deploy workflow and the pull-based deployment agent, verifying health, rolling back, backing up and restoring the database, and removing a player's data. Use when asked to deploy, roll back, check an environment, restore a backup or change deploy/, the deployment workflows or the agent.
---

# Operations

Procedures that work the same for every installation. Host names, network
access, credentials and other details of a particular installation are never
written into this repository, its issues, pull requests or logs; they live in
the installation's private configuration.

## How deployment works

- CI publishes images of every `main` commit (`sha-<commit>`). Deployments
  always use the image digest, never a tag.
- The **Deploy** workflow (`.github/workflows/deploy.yml`) only *requests* a
  deployment through the GitHub Deployments API and waits for the result. It
  needs no secrets and never connects to a host.
- The **deployment agent** (`deploy/agent/clanstats_deploy.py`) runs on each
  host every minute. It accepts only deployments created by the workflow, of
  commits on `main`, with images from the project's registry by digest; on
  production only images that succeeded on staging. It backs up the database,
  starts the images with `deploy/compose.yaml`, waits for the health checks,
  runs a smoke test and reports success or failure. A failed step restores the
  previous images.
- Only the repository owner deploys to production.

## Procedures

| Task | How |
|---|---|
| Deploy the newest `main` commit to staging | Happens after CI on `main` (with `CLANSTATS_STAGING_DEPLOYMENTS=true`); by hand: Actions → Deploy → `staging`, version empty |
| Deploy a beta to staging | Actions → Release with channel `beta` (creates the version and deploys it to staging with `CLANSTATS_STAGING_DEPLOYMENTS=true`) |
| Release to production | Actions → Release with channel `stable` (creates the version and deploys it to production with `CLANSTATS_PRODUCTION_DEPLOYMENTS=true`) |
| Roll back production | Actions → Deploy → `production` with an earlier version; it must have run on staging |
| See what runs where | Repository → Environments, or the deployments of a commit |
| Verify an environment | The deployment status (the agent's smoke test), the monitoring dashboard and its alerts (`deploy/monitoring/`) |
| Back up | Automatic: WAL archive, daily base backup and hourly off-site copy (`clanstats-backup`), plus a dump before every deployment; on demand: `deploy/backup/pull-backup.sh` |
| Restore a backup | `clanstats-backup restore [snapshot]` on the host ([operations](../../../docs/operations.md#restoring)); the restored database needs the application version that wrote it or a newer one |
| Set up or change a host | Run the [provisioning playbook](../../../deploy/provisioning/README.md) with the installation's inventory; it can be run again at any time |
| Remove a player's data | [operations docs](../../../docs/operations.md#removing-a-players-data) |

## Rules

- Never deploy by running Compose by hand while the agent is active; request a
  deployment instead, so that every change is recorded on GitHub.
- Never weaken the agent's checks to make a deployment pass. A rejected
  deployment means the request is wrong (not on `main`, not tested on staging).
- Schema changes follow the [db-migration skill](../db-migration/SKILL.md):
  the previous version must keep working against the new schema, because a
  rollback restores images, not the database.
- Agents never deploy, roll back, restore or change environment settings
  unless the maintainer asks for that action explicitly.
- Changes to `deploy/` are verified by `deploy/agent/e2e/run.sh` (runs in CI)
  and the unit tests in `deploy/agent/`.
