import { ApiType } from '../../api/api';
import { isTag, tagFromPath } from '../../core/clan-tag';

type Clan = ApiType<'ClanSummaryResponse'>;
type Member = ApiType<'ClanMemberResponse'>;

/** The members of a clan. */
export interface Roster {
  readonly clan: Clan;
  readonly members: readonly Member[];
}

export interface MemberMatch {
  readonly name: string;
  readonly tag: string;
  readonly clanName: string;
}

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

/** Members of the clans whose name or tag contains the query, from two characters on. */
export function matchMembers(rosters: readonly Roster[], query: string): MemberMatch[] {
  const text = query.trim().toLowerCase();
  if (text.length < 2) {
    return [];
  }
  return rosters
    .flatMap(({ clan, members }) =>
      members
        .filter(
          (member) =>
            member.name.toLowerCase().includes(text) || member.tag.toLowerCase().includes(text),
        )
        .map((member) => ({ name: member.name, tag: member.tag, clanName: clan.name })),
    )
    .sort((a, b) => a.name.localeCompare(b.name));
}
