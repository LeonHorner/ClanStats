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
| [imprint.de.html](imprint.de.html) | Imprint in German |
| [imprint.en.html](imprint.en.html) | Imprint in English |
| [privacy.de.html](privacy.de.html) | Privacy policy in German |
| [privacy.en.html](privacy.en.html) | Privacy policy in English |
| [terms.de.html](terms.de.html) | Terms of use in German |
| [terms.en.html](terms.en.html) | Terms of use in English |

The templates follow German law (imprint according to § 5 DDG, GDPR). An
installation elsewhere needs documents for its own jurisdiction.

Update the templates when the data processing or the offer changes, for
example a new kind of collected data, a different retention, new browser
storage, user accounts or a changed API.
