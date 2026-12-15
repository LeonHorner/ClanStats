import { ApiType } from '../../api/api';
import { leagueRounds, leagueRows } from './war-league.logic';
import { testTag } from '../../testing/tags';

type War = ApiType<'WarResponse'>;
type Member = ApiType<'LeagueMemberResponse'>;

const member = (name: string, stars: number, destruction: number, extra: Partial<Member> = {}) => ({
  name,
  tag: testTag(name),
  stars,
  destruction,
  attacks: 3,
  missedAttacks: 0,
  wars: 3,
  ...extra,
});

const war = (round: number, extra: Partial<War> = {}): War => ({
  attacksPerMember: 1,
  teamSize: 15,
  state: 'ended',
  result: 'win',
  preparationStartTime: `2026-12-0${String(round)}T08:00:00Z`,
  startTime: `2026-12-0${String(round + 1)}T08:00:00Z`,
  endTime: `2026-12-0${String(round + 2)}T08:00:00Z`,
  clan: { name: 'Example Clan', tag: '#2PQ0LY', stars: 30, destruction: 90, badgeUrl: null },
  opponent: {
    name: `Rival ${String(round)}`,
    tag: '#9QGRJC',
    stars: 25,
    destruction: 80,
    badgeUrl: null,
  },
  league: { season: '2026-12', round },
  ...extra,
});

describe('war league logic', () => {
  it('ranks members by stars, then destruction, then name', () => {
    const rows = leagueRows([
      member('Kiesel', 10, 500),
      member('Aurora', 12, 400),
      member('Bergfried', 10, 520),
      member('Amsel', 10, 500),
    ]);

    expect(rows.map((row) => [row.rank, row.name])).toEqual([
      [1, 'Aurora'],
      [2, 'Bergfried'],
      [3, 'Amsel'],
      [4, 'Kiesel'],
    ]);
  });

  it('keeps attacks, wars and missed attacks', () => {
    const [row] = leagueRows([member('Aurora', 6, 250, { attacks: 2, wars: 3, missedAttacks: 1 })]);

    expect(row).toEqual({
      rank: 1,
      name: 'Aurora',
      tag: testTag('Aurora'),
      stars: 6,
      attacks: 2,
      wars: 3,
      missedAttacks: 1,
    });
  });

  it('lists the rounds in order with score and result', () => {
    const rounds = leagueRounds([
      war(2, { result: 'lose' }),
      war(1),
      war(3, { state: 'in_war', result: null }),
    ]);

    expect(rounds).toEqual([
      {
        round: 1,
        opponent: 'Rival 1',
        stars: 30,
        opponentStars: 25,
        result: 'win',
        state: 'ended',
        key: '2026-12-01T08:00:00Z',
      },
      {
        round: 2,
        opponent: 'Rival 2',
        stars: 30,
        opponentStars: 25,
        result: 'lose',
        state: 'ended',
        key: '2026-12-02T08:00:00Z',
      },
      {
        round: 3,
        opponent: 'Rival 3',
        stars: 30,
        opponentStars: 25,
        result: null,
        state: 'in_war',
        key: '2026-12-03T08:00:00Z',
      },
    ]);
  });
});
