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

**When deployments happen:** every `main` commit goes to staging after CI has
published its images; a release (Actions → Release) goes to production. Both
are switched on with repository variables once the hosts exist (see
[repository settings](development.md#repository-settings)). To deploy by hand
or roll back, run the Deploy workflow for the environment, with an earlier
version for a rollback. Only the repository owner may release and deploy to
production.

To deploy continuously to production later, add a job to CI that calls the
Deploy workflow for production after the staging deployment succeeded; the
agent's checks stay the same.

The backups made before each deployment are kept on the host
(`CLANSTATS_KEEP_BACKUPS`, default 10). They do not replace scheduled off-site
backups. To restore one, stop the backend, restore it with `pg_restore --clean
--if-exists` inside the postgres container and start the backend again.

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
