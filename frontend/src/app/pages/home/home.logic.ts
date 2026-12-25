import { ApiType } from '../../api/api';
import { SearchEntry } from '../../core/history.logic';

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

/** The visited clans, the latest first, without those ClanStats no longer lists. */
export function visitedClans(clans: readonly Clan[], tags: readonly string[]): Clan[] {
  return tags
    .map((tag) => clans.find((clan) => clan.tag === tag))
    .filter((clan) => clan !== undefined);
}

/** The searches without the clans that are already shown as visited. */
export function searchesWithout(
  searches: readonly SearchEntry[],
  shown: readonly Clan[],
): SearchEntry[] {
  return searches.filter(
    (search) => search.kind !== 'clan' || !shown.some((clan) => clan.tag === search.tag),
  );
}

/** The clans that are not among the given tags: followed clans first, then by name. */
export function clansExcept(clans: readonly Clan[], tags: readonly string[]): Clan[] {
  return matchClans(clans, '').filter((clan) => !tags.includes(clan.tag));
}

/** A text split around the first place that matches the query; `match` is empty without one. */
export function splitMatch(
  text: string,
  query: string,
): { before: string; match: string; after: string } {
  const wanted = query.trim().toLowerCase();
  const start = text.toLowerCase().indexOf(wanted);
  if (start < 0) {
    return { before: text, match: '', after: '' };
  }
  const end = start + wanted.length;
  return { before: text.slice(0, start), match: text.slice(start, end), after: text.slice(end) };
}

/** The request for the players matching the query, or undefined for less than two characters. */
export function playerSearchUrl(query: string): string | undefined {
  const text = query.trim();
  return text.length < 2 ? undefined : '/api/v1/players?limit=50&query=' + encodeURIComponent(text);
}
