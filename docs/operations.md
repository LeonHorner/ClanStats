# Operations

Tasks of the operator of an installation. Settings are environment variables
(see the backend section of [development](development.md#backend) for the
list); details of a particular installation, such as hosts and contacts, are
kept outside this repository.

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
