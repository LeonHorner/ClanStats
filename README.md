<p align="center">
  <img src="frontend/public/icons/icon-192.png" width="96" height="96" alt="">
</p>

# ClanStats

ClanStats shows how your Clash of Clans clan is doing: Clan Games, wars, Raid
Weekends and donations, with the history of every member. Open
**[clanstats.app](https://clanstats.app)** in your browser. It is free and needs
no account.

## What you can see

- **Clan Games:** the points of every member, who reached the clan's target and
  how much is still missing, and all earlier events.
- **Clan wars:** every attack with its stars and destruction, missed attacks and
  the results of past wars.
- **Clan War League:** the rounds of each season and who missed attacks.
- **Raid Weekends:** capital gold, and who left attacks unused.
- **Donations:** troops donated and received by every member, per season.
- **Members and players:** the current members of a clan, and a page for every
  player with their results over time.

## Getting started

1. Open [clanstats.app](https://clanstats.app) and search for your clan or your
   player name. The tag from the game (`#…`) works as well.
2. Open your clan to compare its members, or your own page to see your results.
3. Share the link in the clan chat, or add the site to your home screen to open
   it like an app.

ClanStats works on phones and computers, in English and German, with a light and
a dark design.

## Questions

**Why can't I find my clan?**
ClanStats does not cover all clans, only those chosen by the operator of the
site. You find these clans and their current and former members. To follow other
clans, you can [run ClanStats yourself](deploy/README.md).

**Why is there nothing from before a certain date?**
ClanStats records data from the day it starts to follow a clan. The game does not
provide the full history afterwards.

**Where does the data come from, and can I have mine removed?**
It is public game data from the official Clash of Clans API. The
[privacy policy](https://clanstats.app/en/legal/privacy) explains what is stored
and how to object.

**Something is wrong or missing. Where can I report it?**
[Open an issue](https://github.com/LeonHorner/ClanStats/issues/new/choose) to
report a problem, suggest a feature or give feedback. Issues are public, so leave
out names and tags of other players.

## For developers and operators

- [Development](docs/development.md): repository layout, local setup and tests
- [Architecture](docs/architecture.md): system design and technology decisions
- [Deployment](deploy/README.md) and [operations](docs/operations.md): running an
  installation
- [Releasing](docs/releasing.md): versioning and release process
- [Contributing](CONTRIBUTING.md) and [security policy](SECURITY.md)

## License

ClanStats is licensed under the [GNU Affero General Public License v3.0](LICENSE).
Anyone who runs a modified version as a network service must offer its source
code to the service's users.

ClanStats is not affiliated with, endorsed, sponsored, or specifically approved by
Supercell. Clash of Clans is a trademark of Supercell.
