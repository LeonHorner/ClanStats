import { ApiType } from '../../api/api';
import { warResultsByMonth } from './overview.logic';

type War = ApiType<'WarResponse'>;

const war = (preparationStartTime: string, state: string, result: string | null): War => ({
  attacksPerMember: 2,
  teamSize: 15,
  state,
  result,
  preparationStartTime,
  startTime: preparationStartTime,
  endTime: preparationStartTime,
  clan: { name: 'Example Clan', tag: '#2PQ0LY', stars: 30, destruction: 90, badgeUrl: null },
  opponent: { name: 'Rival Clan', tag: '#9QGRJC', stars: 25, destruction: 80, badgeUrl: null },
  league: null,
});

describe('overview logic', () => {
  it('counts the results of ended wars per month, oldest first', () => {
    const months = warResultsByMonth([
      war('2026-12-20T08:00:00Z', 'in_war', null),
      war('2026-12-10T08:00:00Z', 'ended', 'win'),
      war('2026-12-02T08:00:00Z', 'ended', 'lose'),
      war('2026-10-30T08:00:00Z', 'ended', 'tie'),
      war('2026-10-12T08:00:00Z', 'ended', 'win'),
      war('2026-09-12T08:00:00Z', 'ended', 'win'),
      war('2026-09-02T08:00:00Z', 'ended', 'win'),
    ]);

    expect(months).toEqual([
      { month: '2026-09', wins: 2, losses: 0, ties: 0 },
      { month: '2026-10', wins: 1, losses: 0, ties: 1 },
      { month: '2026-12', wins: 1, losses: 1, ties: 0 },
    ]);
  });

  it('has no months without ended wars', () => {
    expect(warResultsByMonth([war('2026-12-20T08:00:00Z', 'preparation', null)])).toEqual([]);
  });
});
