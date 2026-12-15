import { ApiType } from '../../api/api';

type Member = ApiType<'ClanMemberResponse'>;

/** Members ordered by role, leader first, then by name; filtered by part of a name or tag. */
export function memberRows(members: readonly Member[], query: string): Member[] {
  const text = query.trim().toLowerCase();
  return members
    .filter(
      (member) =>
        member.name.toLowerCase().includes(text) || member.tag.toLowerCase().includes(text),
    )
    .sort((a, b) => roleOrder(a.role) - roleOrder(b.role) || a.name.localeCompare(b.name));
}

const ROLES = ['leader', 'co_leader', 'elder', 'member'];

function roleOrder(role: string): number {
  const index = ROLES.indexOf(role);
  return index < 0 ? ROLES.length : index;
}
