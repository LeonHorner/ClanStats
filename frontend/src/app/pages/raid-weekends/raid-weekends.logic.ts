import { ApiType } from '../../api/api';

type Member = ApiType<'RaidMemberResponse'>;
type Weekend = ApiType<'RaidWeekendResponse'>;

export interface RaidRow {
  readonly rank: number;
  readonly name: string;
  readonly tag: string;
  readonly loot: number;
  readonly attacks: number;
  readonly attackLimit: number;
  readonly unusedAttacks: number;
}

/** Members of a Raid Weekend, ranked by capital gold looted, then by name. */
export function raidRows(members: readonly Member[]): RaidRow[] {
  return [...members]
    .sort((a, b) => b.capitalLoot - a.capitalLoot || a.name.localeCompare(b.name))
    .map((member, index) => ({
      rank: index + 1,
      name: member.name,
      tag: member.tag,
      loot: member.capitalLoot,
      attacks: member.attacks,
      attackLimit: member.attackLimit,
      unusedAttacks: member.unusedAttacks,
    }));
}

/** Raid medals of the weekend's offense and defense; null while the weekend runs. */
export function raidMedals(weekend: Weekend): number | null {
  const { offensiveReward, defensiveReward } = weekend;
  return offensiveReward == null && defensiveReward == null
    ? null
    : (offensiveReward ?? 0) + (defensiveReward ?? 0);
}
