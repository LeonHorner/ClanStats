import { PageHarness, clanResponse } from '../../testing/page-harness';

const CLAN = '/api/v1/clans/2PQ0LY';
const START = '2026-12-11T07:00:00Z';

const weekend = {
  startTime: START,
  endTime: '2026-12-14T07:00:00Z',
  state: 'ended',
  capitalTotalLoot: 54_200,
  raidsCompleted: 4,
  totalAttacks: 17,
  unusedAttacks: 1,
  attackers: 3,
  enemyDistrictsDestroyed: 30,
  offensiveReward: 1000,
  defensiveReward: 240,
};

describe('RaidWeekends page', () => {
  it('shows the newest weekend with its loot, medals and members', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/raid-weekends', '2026-12-15T10:00:00Z');
    await page.respondAll({
      [CLAN]: clanResponse,
      [`${CLAN}/raid-weekends?limit=100`]: { items: [weekend], nextCursor: null },
    });
    await page.respond(`${CLAN}/raid-weekends/${START}`, {
      weekend,
      members: [
        {
          name: 'Kiesel',
          tag: '#P2Y8GR',
          attacks: 5,
          attackLimit: 6,
          unusedAttacks: 1,
          capitalLoot: 19_800,
        },
        {
          name: 'Aurora',
          tag: '#8YQ2PL',
          attacks: 6,
          attackLimit: 6,
          unusedAttacks: 0,
          capitalLoot: 28_400,
        },
      ],
    });

    expect(page.text('app-period-switcher h2')).toBe('Dec 11 – 14');
    expect(page.text('app-period-switcher .meta')).toBe('Ended');
    expect(page.texts('.strip .kpi .number')).toEqual(['54,200', '17', '30']);
    expect(page.text('.strip app-pill')).toBe('1,240 raid medals');
    expect(page.texts('.table tbody a')).toEqual(['Aurora', 'Kiesel']);
    expect(page.texts('.table tbody app-pill')).toEqual(['1 unused']);
    page.verify();
  });

  it('counts down a running weekend', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/raid-weekends', '2026-12-13T01:30:00Z');
    const running = { ...weekend, state: 'ongoing', offensiveReward: null, defensiveReward: null };
    await page.respondAll({
      [CLAN]: clanResponse,
      [`${CLAN}/raid-weekends?limit=100`]: { items: [running], nextCursor: null },
    });
    await page.respond(`${CLAN}/raid-weekends/${START}`, { weekend: running, members: [] });

    expect(page.text('app-period-switcher .meta')).toBe('Running · ends in 1 day 5 h');
    expect(page.element.querySelector('.strip app-pill')).toBeNull();
  });
});
