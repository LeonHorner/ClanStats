# Operations

Tasks of the operator of an installation. Settings are environment variables
(see the backend section of [development](development.md#backend) for the
list); details of a particular installation, such as hosts and contacts, are
kept outside this repository.

## Deploying

Every environment (staging and production) is a host that runs
[`deploy/compose.yaml`](../deploy/compose.yaml) and the
[deployment agent](../deploy/agent/clanstats_deploy.py); setting one up is
described in [deploy/README.md](../deploy/README.md#setting-up-a-host).

- **Request:** the **Deploy** workflow (Actions → Deploy) asks GitHub for a
  deployment of the images CI tested for a commit and waits for the result.
  The host is never contacted.
- **Carry out:** the agent on the host checks every minute for a new
  deployment of its environment. It accepts only requests of the Deploy
  workflow, for commits on `main`, with the project's images by digest, and on
  production only images that succeeded on staging. It reports *in progress*,
  backs up the database, pulls and starts the images, waits for the health
  checks, runs a smoke test (health, both languages, the API) and reports
  *success* or *failure*.
- **Failure:** the previous images are started again and the deployment shows
  the failed step. The database is not restored automatically; migrations keep
  the previous version working (see the
  [db-migration skill](../.agents/skills/db-migration/SKILL.md)).
- **Status:** the repository's **Environments** page lists what runs where,
  with the history of every deployment. The workflow run fails when the
  deployment fails.
- **Version:** the footer of the website names the running version: the release,
  linked to its notes, or between two releases the commit, linked to GitHub.
  The agent looks up the release of the commit when it deploys, so a commit
  that is released later keeps showing the commit until its next deployment.
  Changes to the agent or to `deploy/compose.yaml` reach a host only when the
  provisioning playbook runs again.

**When deployments happen:** every `main` commit goes to staging after CI has
published its images; a stable release (Actions → Release) goes to production, a beta to
staging until the next `main` commit. Both environments are switched on with repository variables once the hosts exist (see
[repository settings](development.md#repository-settings)). To deploy by hand
or roll back, run the Deploy workflow for the environment, with an earlier
version for a rollback. Only the repository owner may release and deploy to
production.

To deploy continuously to production later, add a job to CI that calls the
Deploy workflow for production after the staging deployment succeeded; the
agent's checks stay the same.

## Backups

Three kinds of backup protect the data. The provisioning sets them up; the
off-site repository and its password come from the installation.

| Backup | When | Where | Kept |
|---|---|---|---|
| WAL archive | Continuously, every finished WAL segment, at the latest after `CLANSTATS_ARCHIVE_TIMEOUT` (default 1 hour) | Host (`/srv/clanstats/backups/wal`), copied off-site hourly | Locally from the oldest local base backup on |
| Base backup (`pg_basebackup`) | Daily (`clanstats_backup_time`, UTC) | Host (`backups/base`), copied off-site | Locally the newest 2; off-site 7 daily, 5 weekly, 12 monthly snapshots |
| Logical dump (`pg_dump`) | Before every deployment | Host (`backups/`) | The newest 10 |

The off-site copy is a [restic](https://restic.net/) repository: encrypted,
deduplicated and on any storage restic supports (SFTP, S3 and others). A base
backup plus the archived WAL restores the database to the newest archived
segment, so at most `CLANSTATS_ARCHIVE_TIMEOUT` of changes can be lost when the
host is lost, and at most one hour more when the copy to off-site has not run
yet. Monitoring alerts when the daily backup has not succeeded for 26 hours
(`ClanStatsBackupMissing`).

The script is [deploy/backup/clanstats-backup](../deploy/backup/clanstats-backup);
the timers `clanstats-backup` (daily) and `clanstats-backup-sync` (hourly) run
it, and `journalctl -u clanstats-backup` shows its log.

### A backup on demand

From a maintainer machine with SSH access and sudo on the host:

```bash
deploy/backup/pull-backup.sh <ssh destination> [directory]
```

It writes a logical dump (`clanstats-<time>.pgc`) to the directory. Restore it
with `pg_restore --no-owner -d <database>` into any PostgreSQL of the same or a
newer major version.

### Restoring

On the host, as root, with the backup settings:

```bash
sudo systemd-run --pipe --wait -p EnvironmentFile=/etc/clanstats/backup.env \
  /usr/local/bin/clanstats-backup restore [snapshot]
```

It takes the newest off-site snapshot unless one is given (`restic snapshots`
lists them), stops the stack, replaces the database with the snapshot's newest
base backup, replays all archived WAL and starts the services that were
running. On a new host, provision it first and put `clanstats.env` in place;
then restore and deploy the version that ran (Actions → Deploy).

To roll back the database to a dump taken before a deployment instead, use
`rollback` with one of the files in `/srv/clanstats/backups`:

```bash
sudo systemd-run --pipe --wait -p EnvironmentFile=/etc/clanstats/backup.env \
  /usr/local/bin/clanstats-backup rollback /srv/clanstats/backups/clanstats-<time>-<label>.dump
```

It stops the backend, replaces the database in one transaction and starts the
backend again; if it fails, the database is unchanged. Everything written since
the dump is lost, so take a dump of the current state first. Do not use
`pg_restore --clean`: it cannot drop the partitioned tables.

Restoring is tested in CI on every change: `deploy/backup/tests/run.sh`
backs up, loses the database and every local backup, restores from the
off-site copy and checks that every row is back, including rows written after
the last base backup. It also rolls back to a dump.

## Removing a player's data

ClanStats stores public game data of the players in the tracked clans. A tag
identifies a player's account, so a player can object to the processing and
ask for their data to be removed. Requests arrive through the contact in the
legal notice.

1. Check that the request concerns the account: for example, ask the player
   to put a short code into their in-game clan chat or profile, or confirm it
   with a clan leader who knows them.
2. Add the player's tag to `CLANSTATS_EXCLUDED_PLAYERS` (comma-separated) and
   restart the backend.
3. At startup the backend deletes the player's own responses, removes them
   from all other stored responses and deletes everything derived from them:
   player, memberships, Clan Games results, donations, war participations and
   attacks, Raid Weekend results. Attacks of other players against them keep
   their result, with `#0` instead of their tag. From then on the player is
   left out of everything that is collected. The log line
   `Excluded players: … added` confirms the exclusion without naming the
   player.
4. Backups still contain the data until they expire under the backup
   retention. Tell the player when the deletion is complete and how long
   backups are kept.

Removing a tag from the list ends the exclusion: the player is collected again
from then on, but the deleted history does not come back.
