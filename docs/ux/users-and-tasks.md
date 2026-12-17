# Users and tasks

Assumption-based description of who uses ClanStats and what they need to do.
It is the reference for frontend design (`ux-design` skill) and usability
reviews (`usability-review` skill); review reports are in
[reviews/](reviews/). The content is a set of assumptions, not research
results; update it when feedback shows otherwise.

ClanStats is self-hosted: each installation tracks its own clan or clan family
(`CLANSTATS_TRACKED_CLANS`). In v1.0.0 all data is public and needs no account.
Later versions add accounts, clan leaders deciding what is public, personal
views and tracking other clans on request; v1.0.0 must not block them (see
[Later](#later)).

## User groups

### Clan leaders and co-leaders

- **Goals:** make fair, well-founded decisions about promotions, rewards,
  warnings and removals; see whether members meet the clan's rules (for
  example a Clan Games target); follow how the clan or clan family develops.
- **Situation of use:** mostly on a phone, often while the game is open or
  during a discussion in the clan chat; links are shared in the chat. Peaks
  after the Clan Games end, after each war and at the end of a season; a few
  times per week otherwise. On a desktop for longer reviews, for example
  before promotions or at the end of a season, comparing many members and
  seasons at once.

### Clan members

- **Goals:** know their own Clan Games points and what is still missing to the
  target, see their war results and compare themselves with the clan.
- **Situation of use:** on a phone, in short visits, opened from a link in the
  clan chat or a saved bookmark. Most frequent while the Clan Games run.
  Many know their in-game name but not their player tag.

After v1.0.0, leaders also decide which data is public and whether
co-leaders may change the clan's settings, and members get a personal view of
their own performance.

Operators who install ClanStats configure it through environment variables and
the documentation, not through the interface.

## Top tasks

Ordered by importance. Pages refer to the scope of #14.

| # | Question users want answered | User group | Page or feature |
|---|---|---|---|
| 1 | Who reached the Clan Games target this season, and who did not? | Leaders | Clan Games season view of a clan, with the configurable target (#55) |
| 2 | How many Clan Games points do I have, and how many are still missing? | Members | Player details; Clan Games season view (#55) |
| 3 | Who missed attacks in the current or last war, and how did each attack go? | Leaders, members | Clan war views |
| 4 | How reliable has a member been over the last seasons in Clan Games, wars and donations? | Leaders | Player details with history (#56) |
| 5 | Who donated and received how many troops this season? | Leaders, members | Clan overview member table (#56) |
| 6 | How is the clan developing over time: Clan Games totals, war results, members joining and leaving? | Leaders | Clan overview with history charts |
| 7 | Where is my page or my clan's page? | Members, leaders | Landing page with search by name or tag over the tracked clans |

## Devices

Phones come first: every top task must work there. Desktop matters as well
and must use the space instead of stretching the phone layout: more table
columns, several seasons side by side, charts next to the tables they
explain.

## Later

Tasks after v1.0.0. They are listed here so that v1.0.0 designs leave room for
them: navigation has a place for signing in and a personal area, and pages do
not assume that every visitor sees the same data.

| # | Question users want answered | User group | Page or feature |
|---|---|---|---|
| 8 | Who can see our clan's data, and who may change that? | Leaders | Clan settings (#60) |
| 9 | Which data of my clan may I see? | Members | Sign-in and clan visibility (#60) |
| 10 | How am I doing over time compared with my clan, and how has my clan developed? | Members | Personal view (#61) |
| 11 | How does our clan family perform as a whole? | Leaders | Clan family overview (#57) |
| 12 | Who missed attacks in the Clan War League, per round and season? | Leaders | Clan War League views (#62) |
| 13 | Who attacked in the Raid Weekend, and who left attacks unused? | Leaders | Raid Weekend view (#63) |

## Terminology

Use the wording of the game client. Some concepts have no name in the game,
only community jargon (marked *community*); for those the interface uses plain
words that players understand without knowing the jargon.

| Term (English) | Term (German) | Meaning |
|---|---|---|
| Clan | Clan | A group of up to 50 players |
| Clan family *(community)* | Clan-Familie | Several clans run together, for example a main and a feeder clan |
| Leader, Co-Leader, Elder, Member | Anführer, Vize-Anführer, Ältester, Mitglied | Clan roles |
| Player tag, clan tag | Spieler-Tag, Clan-Tag | Unique id starting with `#`; always shown next to the name |
| Town Hall | Rathaus | The player's main building; its level indicates progress |
| Season | Saison | The monthly game season; donations reset with it |
| Clan Games | Clanspiele | Recurring event in which players earn points for the clan |
| Points, points cap *(community)* | Punkte, Punktelimit | Points earned per player in one Clan Games event, and the most that count |
| Target *(community)* | Ziel | Minimum points set by the clan, configurable per installation |
| Clan war | Clankrieg | A war against another clan |
| Preparation day, battle day | Vorbereitungstag, Kampftag | The two phases of a war |
| Attack, stars, destruction | Angriff, Sterne, Zerstörung | An attack earns 0 to 3 stars and a destruction percentage |
| Missed attack *(community)* | Ausgelassener Angriff | An attack a war participant did not use |
| Clan War League | Clankriegsliga | Monthly league of wars; tracked after v1.0.0 (#62) |
| Raid Weekend, Clan Capital | Raid-Wochenende, Clanhauptstadt | Weekly attacks on other clans' capitals; tracked after v1.0.0 (#63) |
| Donations, received | Spenden, Erhalten | Troops given to and received from clan mates in the current season |
