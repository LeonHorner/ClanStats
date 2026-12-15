import { ApiType } from '../../api/api';
import { playerWarRows } from './player.logic';

type War = ApiType<'WarResponse'>;

const war = (preparationStartTime: string, state: string, result: string | null): War => ({
  attacksPerMember: 2,
  teamSize: 15,
  state,
  result,
  preparationStartTime,
  startTime: '2026-12-15T08:00:00Z',
  endTime: '2026-12-16T08:00:00Z',
  clan: { name: 'Example Clan', tag: '#2PQ0LY', stars: 30, destruction: 90, badgeUrl: null },
  opponent: { name: 'Rival Clan', tag: '#9QGRJC', stars: 25, destruction: 80, badgeUrl: null },
  league: null,
});

describe('player logic', () => {
  it('lists the wars of a player with link, opponent and attacks', () => {
    const rows = playerWarRows([
      {
        // A running war has no result yet, whatever the game reports so far.
        war: war('2026-12-14T08:00:00Z', 'in_war', 'win'),
        mapPosition: 3,
        attacks: [
          { defenderTag: '#9RJ2', stars: 3, destruction: 100, order: 5, durationSeconds: 80 },
        ],
      },
      { war: war('2026-12-10T08:00:00Z', 'ended', 'win'), mapPosition: 4, attacks: [] },
    ]);

    expect(rows.map((row) => [row.link, row.opponent, row.result])).toEqual([
      ['/clans/2PQ0LY/wars/2026-12-14T08:00:00Z', 'Rival Clan', null],
      ['/clans/2PQ0LY/wars/2026-12-10T08:00:00Z', 'Rival Clan', 'win'],
    ]);
    expect(rows[0].slots.map((slot) => slot.kind)).toEqual(['used', 'open']);
    expect(rows[1].slots.map((slot) => slot.kind)).toEqual(['missed', 'missed']);
  });
});
