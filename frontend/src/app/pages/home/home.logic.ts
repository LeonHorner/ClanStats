import { ApiType } from '../../api/api';
import { isTag, tagFromPath } from '../../core/clan-tag';

type Clan = ApiType<'ClanSummaryResponse'>;

/** The clans whose name or tag contains the query: followed clans first, then by name. */
export function matchClans(clans: readonly Clan[], query: string): Clan[] {
  const text = query.trim().toLowerCase();
  return clans
    .filter(
      (clan) => clan.name.toLowerCase().includes(text) || clan.tag.toLowerCase().includes(text),
    )
    .sort((a, b) => Number(b.tracked) - Number(a.tracked) || a.name.localeCompare(b.name));
}

/** The tag a visitor typed, upper case with `#`, or null if the text is no tag. */
export function parseTag(text: string): string | null {
  const trimmed = text.trim();
  return isTag(trimmed) ? tagFromPath(trimmed) : null;
}

/** The request for the players matching the query, or undefined for less than two characters. */
export function playerSearchUrl(query: string): string | undefined {
  const text = query.trim();
  return text.length < 2 ? undefined : '/api/v1/players?limit=50&query=' + encodeURIComponent(text);
}
