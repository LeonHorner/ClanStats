import { ApiType } from '../../api/api';
import { raidMedals, raidRows } from './raid-weekends.logic';
import { testTag } from '../../testing/tags';

type Weekend = ApiType<'RaidWeekendResponse'>;

const member = (name: string, capitalLoot: number, attacks: number) => ({
  name,
  tag: testTag(name),
  capitalLoot,
  attacks,
  attackLimit: 6,
  unusedAttacks: 6 - attacks,
});

const weekend = (extra: Partial<Weekend> = {}): Weekend => ({
  startTime: '2026-12-11T07:00:00Z',
  endTime: '2026-12-14T07:00:00Z',
  state: 'ended',
  capitalTotalLoot: 100_000,
  raidsCompleted: 4,
  totalAttacks: 120,
  unusedAttacks: 6,
  attackers: 20,
  enemyDistrictsDestroyed: 30,
  offensiveReward: 1000,
  defensiveReward: 240,
  ...extra,
});

describe('raid weekends logic', () => {
  it('ranks members by capital gold, then name', () => {
    const rows = raidRows([
      member('Kiesel', 100, 6),
      member('Aurora', 200, 5),
      member('Amsel', 100, 4),
    ]);

    expect(rows.map((row) => [row.rank, row.name])).toEqual([
      [1, 'Aurora'],
      [2, 'Amsel'],
      [3, 'Kiesel'],
    ]);
    expect(rows[0]).toEqual({
      rank: 1,
      name: 'Aurora',
      tag: testTag('Aurora'),
      loot: 200,
      attacks: 5,
      attackLimit: 6,
      unusedAttacks: 1,
    });
  });

  it('adds up the raid medals once the weekend ended', () => {
    expect(raidMedals(weekend())).toBe(1240);
    expect(raidMedals(weekend({ offensiveReward: null, defensiveReward: null }))).toBeNull();
    expect(raidMedals(weekend({ offensiveReward: 1000, defensiveReward: null }))).toBe(1000);
    expect(raidMedals(weekend({ offensiveReward: null, defensiveReward: 240 }))).toBe(240);
  });
});
