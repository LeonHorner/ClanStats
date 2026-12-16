# Legal document templates

The legal pages of an installation (`/legal/imprint`, `/legal/privacy`,
`/legal/terms`) show HTML fragments that the operator puts into the directory
`CLANSTATS_LEGAL_DIR` of the frontend. A document in the page's language
(`privacy.de.html`, `privacy.en.html`) is preferred to one for all languages
(`privacy.html`). Scripts and styles in the fragments are removed.

This directory holds templates that describe what ClanStats actually
processes. Copy them, replace every `[…]` placeholder and remove sections
that do not apply. They are a starting point, not legal advice: have the
result checked for your jurisdiction. Keep the filled-in documents outside
this repository.

| Template | Content |
|---|---|
| [privacy.de.html](privacy.de.html) | Privacy policy in German |
| [privacy.en.html](privacy.en.html) | Privacy policy in English |

Update the templates when the data processing changes, for example a new
kind of collected data, a different retention or new browser storage.
