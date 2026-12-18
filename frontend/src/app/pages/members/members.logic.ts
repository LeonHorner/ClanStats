import { ApiType } from '../../api/api';

type Member = ApiType<'ClanMemberResponse'>;

export type MemberSortKey = 'name' | 'role' | 'townHall' | 'joined' | 'donated';

/** The column the members table is sorted by. */
export interface MemberSort {
  readonly key: MemberSortKey;
  readonly descending: boolean;
}

/** Leader first, then co-leaders, elders and members. */
export const DEFAULT_SORT: MemberSort = { key: 'role', descending: false };

/**
 * The sort after a click on a column. A new column sorts the useful way round: highest Town Hall
 * and most donations first, everything else ascending. A second click reverses it.
 */
export function nextSort(current: MemberSort, key: MemberSortKey): MemberSort {
  if (current.key === key) {
    return { key, descending: !current.descending };
  }
  return { key, descending: key === 'townHall' || key === 'donated' };
}

/**
 * Members filtered by part of a name or tag and sorted by a column, then by name. Donations are
 * the troops each member donated this season, by tag.
 */
export function memberRows(
  members: readonly Member[],
  query: string,
  sort: MemberSort = DEFAULT_SORT,
  donated: ReadonlyMap<string, number> = new Map(),
): Member[] {
  const text = query.trim().toLowerCase();
  const compare = comparator(sort.key, donated);
  const direction = sort.descending ? -1 : 1;
  return members
    .filter(
      (member) =>
        member.name.toLowerCase().includes(text) || member.tag.toLowerCase().includes(text),
    )
    .sort((a, b) => direction * compare(a, b) || a.name.localeCompare(b.name));
}

function comparator(
  key: MemberSortKey,
  donated: ReadonlyMap<string, number>,
): (a: Member, b: Member) => number {
  switch (key) {
    case 'name':
      return (a, b) => a.name.localeCompare(b.name);
    case 'role':
      return (a, b) => roleOrder(a.role) - roleOrder(b.role);
    case 'townHall':
      return (a, b) => a.townHallLevel - b.townHallLevel;
    case 'joined':
      return (a, b) => Date.parse(a.joinedAt) - Date.parse(b.joinedAt);
    case 'donated':
      return (a, b) => (donated.get(a.tag) ?? 0) - (donated.get(b.tag) ?? 0);
  }
}

const ROLES = ['leader', 'co_leader', 'elder', 'member'];

function roleOrder(role: string): number {
  const index = ROLES.indexOf(role);
  return index < 0 ? ROLES.length : index;
}
