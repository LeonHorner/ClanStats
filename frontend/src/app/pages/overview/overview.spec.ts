import { TestBed } from '@angular/core/testing';
import { PageHarness, clanResponse } from '../../testing/page-harness';

const CLAN = '/api/v1/clans/2PQ0LY';
const START = '2026-12-22T08:00:00Z';

const result = (name: string, tag: string, points: number) => ({
  name,
  tag,
  points,
  reachedCap: false,
  pointsInAllEvents: 9000,
  target: 1000,
  targetStatus: points >= 1000 ? 'reached' : 'in_progress',
  lateJoin: null,
});

const DAY_1 = { day: 1, start: START, end: '2026-12-23T08:00:00Z', points: 12_400 };

async function open(families: object[], days: object[] = [DAY_1]) {
  const page = await PageHarness.open('/clans/2PQ0LY', '2026-12-25T10:00:00Z');
  await page.respondAll({
    [CLAN]: clanResponse,
    [`${CLAN}/clan-games?limit=100`]: {
      items: [
        {
          start: START,
          end: '2026-12-28T08:00:00Z',
          participants: 6,
          playersAtCap: 0,
          pointsCap: 4000,
          totalPoints: 12_400,
        },
        {
          start: '2026-11-22T08:00:00Z',
          end: '2026-11-28T08:00:00Z',
          participants: 6,
          playersAtCap: 1,
          pointsCap: 4000,
          totalPoints: 30_000,
        },
      ],
      nextCursor: null,
    },
    [`${CLAN}/wars?limit=100`]: {
      items: [
        {
          attacksPerMember: 2,
          teamSize: 15,
          state: 'in_war',
          result: null,
          preparationStartTime: '2026-12-24T08:00:00Z',
          startTime: '2026-12-25T08:00:00Z',
          endTime: '2026-12-26T08:00:00Z',
          clan: {
            name: 'Example Clan',
            tag: '#2PQ0LY',
            stars: 24,
            destruction: 78,
            badgeUrl: null,
          },
          opponent: {
            name: 'Rival Clan',
            tag: '#9QGRJC',
            stars: 21,
            destruction: 70,
            badgeUrl: null,
          },
          league: null,
        },
      ],
      nextCursor: null,
    },
    [`${CLAN}/raid-weekends?limit=1`]: { items: [], nextCursor: null },
    [`${CLAN}/donations`]: {
      from: '2026-12-01T00:00:00Z',
      to: '2026-12-25T10:00:00Z',
      members: [{ name: 'Aurora', tag: '#8YQ2PL', donated: 2140, received: 980 }],
    },
    '/api/v1/families': families,
  });
  await page.respondAll({
    [`${CLAN}/clan-games/${START}`]: [
      result('Aurora', '#8YQ2PL', 4000),
      ...['Bo', 'Cy', 'Di', 'Ed', 'Fa'].map((name, index) =>
        result(name, '#Q' + 'PLRGY'[index], 100 + index),
      ),
    ],
    [`${CLAN}/clan-games/${START}/days`]: { days, players: [] },
  });
  return page;
}

describe('Overview page', () => {
  it('shows the latest Clan Games, war, raid and donations', async () => {
    const page = await open([]);

    expect(page.texts('.grid-auto .kpi-label')).toEqual([
      'Clan Games · day 4 of 6',
      'Clan war · ends in 22 h 0 min',
      'Raid Weekend',
      'Donations · December 2026',
    ]);
    expect(page.texts('.grid-auto .number-lg')).toEqual(['12,400', '2,140']);
    expect(page.text('.grid-auto .score-number')).toBe('24 : 21');
    expect(page.texts('.grid-auto p.meta')).toEqual(['Nothing recorded yet.']);
    page.verify();
  });

  it('shows the five best members and links to all of them', async () => {
    const page = await open([]);

    expect(page.texts('[aria-labelledby="overview-top"] .row-name')).toEqual([
      'Aurora',
      'Fa',
      'Ed',
      'Di',
      'Cy',
    ]);
    expect(page.text('#overview-top + a')).toBe('Show all 6');
    expect(page.element.querySelector('#overview-top + a')?.getAttribute('href')).toBe(
      '/clans/2PQ0LY/clan-games',
    );
  });

  it('shows the average of the members', async () => {
    const page = await open([]);

    expect(page.text('[aria-labelledby="kpi-clan-games"] > span.meta')).toBe(
      'Ø 752 points per member',
    );
  });

  it('leaves out the points per day of an event of which only the totals are known', async () => {
    expect((await open([])).texts('#overview-days')).toHaveLength(1);
    TestBed.resetTestingModule();

    const page = await open([], []);

    expect(page.element.querySelector('#overview-days')).toBeNull();
    expect(page.texts('[aria-labelledby="overview-top"] .pills app-pill')).toEqual([
      '1 reached',
      '5 on the way',
    ]);
  });

  it('links to the clan family', async () => {
    const page = await open([
      { id: 'example', name: 'Example Family', clans: [{ tag: '#2PQ0LY' }, { tag: '#9QGRJC' }] },
    ]);

    expect(page.text('.family-link .row-name')).toBe('Example Family');
    expect(page.text('.family-link .row-sub')).toBe('Clan family · 2 clans');
    expect(page.element.querySelector('.family-link')?.getAttribute('href')).toBe(
      '/families/example',
    );
  });

  it('shows the history of Clan Games and wars', async () => {
    const page = await open([]);

    expect(page.texts('[aria-labelledby="overview-clan-games-history"] tbody th')).toEqual([
      'November 2026',
      'December 2026',
    ]);
    expect(page.texts('[aria-labelledby="overview-clan-games-history"] tbody td')).toEqual([
      '30,000',
      '12,400',
    ]);
    expect(page.element.querySelector('[aria-labelledby="overview-war-history"]')).toBeNull();
  });
});
