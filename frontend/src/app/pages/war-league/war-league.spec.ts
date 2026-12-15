import { PageHarness, clanResponse } from '../../testing/page-harness';

const CLAN = '/api/v1/clans/2PQ0LY';

const season = (key: string, state: string, wins: number) => ({
  season: key,
  state,
  wars: 3,
  wins,
  losses: 1,
  ties: 0,
  stars: 70,
  attacks: 40,
  missedAttacks: 2,
});

const leagueWar = (round: number, state: string, result: string | null) => ({
  attacksPerMember: 1,
  teamSize: 15,
  state,
  result,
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
});

const member = (name: string, tag: string, stars: number, missedAttacks: number) => ({
  name,
  tag,
  stars,
  destruction: 200,
  attacks: 3 - missedAttacks,
  missedAttacks,
  wars: 3,
});

describe('WarLeague page', () => {
  async function open() {
    const page = await PageHarness.open('/clans/2PQ0LY/war-league', '2026-12-04T12:00:00Z');
    await page.respondAll({
      [CLAN]: clanResponse,
      [`${CLAN}/war-league`]: [season('2026-11', 'ended', 5), season('2026-12', 'in_war', 1)],
    });
    await page.respond(`${CLAN}/war-league/2026-12`, {
      season: season('2026-12', 'in_war', 1),
      wars: [leagueWar(2, 'in_war', null), leagueWar(1, 'ended', 'win')],
      members: [member('Kiesel', '#P2Y8GR', 2, 1), member('Aurora', '#8YQ2PL', 6, 0)],
    });
    return page;
  }

  it('shows the newest season with its record', async () => {
    const page = await open();

    expect(page.text('app-period-switcher h2')).toBe('December 2026');
    expect(page.text('app-period-switcher .meta')).toBe('Round 2 running');
    expect(page.texts('.strip app-pill')).toEqual(['1 win', '1 loss']);
    expect(page.element.querySelector('app-period-switcher a')?.getAttribute('href')).toBe(
      '/clans/2PQ0LY/war-league/2026-11',
    );
    page.verify();
  });

  it('lists the rounds with links to their wars', async () => {
    const page = await open();

    const rounds = Array.from(page.element.querySelectorAll('#rounds-heading ~ ul a'));
    expect(rounds.map((round) => round.getAttribute('href'))).toEqual([
      '/clans/2PQ0LY/wars/2026-12-01T08:00:00Z',
      '/clans/2PQ0LY/wars/2026-12-02T08:00:00Z',
    ]);
    expect(page.texts('#rounds-heading ~ ul app-war-result')).toEqual(['Victory', 'running']);
  });

  it('ranks the members by stars and shows missed attacks', async () => {
    const page = await open();

    expect(page.texts('#league-members-heading ~ ul .row-name')).toEqual(['Aurora', 'Kiesel']);
    expect(page.texts('#league-members-heading ~ ul app-pill')).toEqual(['1 missed']);
  });
});
