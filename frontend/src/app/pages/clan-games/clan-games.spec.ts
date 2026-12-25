import { RESPONSE_INIT } from '@angular/core';
import { ApiType } from '../../api/api';
import { CLAN_TAG, PageHarness, clanResponse } from '../../testing/page-harness';

type Result = ApiType<'ClanGamesResultResponse'>;

const CLAN = '/api/v1/clans/2PQ0LY';
const DECEMBER = '2026-12-22T08:00:00Z';
const NOVEMBER = '2026-11-22T08:00:00Z';
const NOW = '2026-12-25T10:00:00Z';

const event = (start: string, end: string, totalPoints: number) => ({
  start,
  end,
  participants: 3,
  playersAtCap: 0,
  pointsCap: 4000,
  totalPoints,
});

const events = {
  items: [
    event(DECEMBER, '2026-12-28T08:00:00Z', 5150),
    event(NOVEMBER, '2026-11-28T08:00:00Z', 9000),
  ],
  nextCursor: null,
};

const result = (name: string, tag: string, points: number, extra: Partial<Result> = {}) => ({
  name,
  tag,
  points,
  reachedCap: false,
  pointsInAllEvents: points + 5000,
  target: 1000,
  targetStatus: points >= 1000 ? 'reached' : 'in_progress',
  lateJoin: null,
  ...extra,
});

const decemberResults = [
  result('Kiesel', '#P2Y8GR', 820),
  result('Aurora', '#8YQ2PL', 4000),
  result('Moosbart', '#90LJQP', 330, {
    lateJoin: { day: 3, joinedAt: '2026-12-24T12:00:00Z', remainingSeconds: 331_200 },
  }),
];

const decemberDays = {
  days: [
    { day: 1, start: DECEMBER, end: '2026-12-23T08:00:00Z', points: 2000 },
    { day: 2, start: '2026-12-23T08:00:00Z', end: '2026-12-24T08:00:00Z', points: 1500 },
    { day: 4, start: '2026-12-25T08:00:00Z', end: '2026-12-26T08:00:00Z', points: 1650 },
  ],
  players: [],
};

async function openDecember(
  url = `/clans/${CLAN_TAG.slice(1)}/clan-games`,
  days: object = decemberDays,
) {
  const page = await PageHarness.open(url, NOW);
  await page.respondAll({
    [CLAN]: clanResponse,
    [`${CLAN}/clan-games?limit=100`]: events,
  });
  await page.respondAll({
    [`${CLAN}/clan-games/${DECEMBER}`]: decemberResults,
    [`${CLAN}/clan-games/${DECEMBER}/days`]: days,
  });
  return page;
}

describe('ClanGames page', () => {
  it('shows the newest event with the clan and the current day', async () => {
    const page = await openDecember();

    expect(page.text('h1')).toBe('Clan Games');
    expect(document.title).toBe('Clan Games · Example Clan · ClanStats');
    expect(
      document.head.querySelector('meta[property="og:description"]')?.getAttribute('content'),
    ).toBe(
      'Clan Games of Example Clan (#2PQ0LY): Clan Games, wars, Raid Weekends and donations with the history of every member.',
    );
    expect(page.text('.page-head .meta')).toBe('Example Clan · #2PQ0LY');
    expect(page.text('app-period-switcher h2')).toBe('December 2026');
    expect(page.text('app-period-switcher .meta')).toBe('Day 4 of 6');
    expect(page.text('.number-lg')).toBe('5,150');
    expect(page.texts('.pills app-pill')).toEqual(['1 reached', '2 on the way']);
    expect(page.texts('.card p.meta')).toEqual([
      'Average per member: 1,717 points',
      'Target per member: 1,000 points',
    ]);
    page.verify();
  });

  it('ranks the members and links them to their pages', async () => {
    const page = await openDecember();

    const rows = Array.from(page.element.querySelectorAll('.table tbody tr'));
    expect(rows.map((row) => row.querySelector('a')?.textContent)).toEqual([
      'Aurora',
      'Kiesel',
      'Moosbart',
    ]);
    expect(rows[0].querySelector('a')?.getAttribute('href')).toBe('/players/8YQ2PL');
    expect(page.texts('tbody app-target-status')).toEqual(['reached', 'on the way', 'on the way']);
  });

  it('shows the points of every member in all events', async () => {
    const page = await openDecember();

    expect(page.texts('.table tbody td:nth-child(4)')).toEqual(['9,000', '5,820', '5,330']);
  });

  it('leaves out the points per day if only the totals of the event are known', async () => {
    const page = await openDecember(undefined, { days: [], players: [] });

    expect(page.element.querySelector('#days-heading')).toBeNull();
    expect(page.element.querySelector('app-bar-chart')).toBeNull();
    expect(page.text('.number-lg')).toBe('5,150');
  });

  it('tells when a member joined during the event', async () => {
    const page = await openDecember();

    expect(page.text('tbody app-late-join-hint')).toBe('Joined on day 3 · 3 days 20 h left then');
  });

  it('shows the points per day up to today', async () => {
    const page = await openDecember();

    expect(page.texts('app-bar-chart tbody th')).toEqual([
      'Day 1',
      'Day 2',
      'Day 3',
      'today',
      'Day 5',
      'Day 6',
    ]);
    expect(page.texts('app-bar-chart tbody td')).toEqual([
      '2,000',
      '1,500',
      '0',
      '1,650',
      'not yet',
      'not yet',
    ]);
  });

  it('filters the members by status from the URL', async () => {
    const page = await openDecember(`/clans/2PQ0LY/clan-games?status=reached`);

    expect(page.texts('tbody a.player-link')).toEqual(['Aurora']);
    expect(page.texts('a.chip[aria-current="true"]')).toEqual(['Reached 1']);
  });

  it('links to the earlier event and shows it as ended', async () => {
    const page = await openDecember();
    expect(page.element.querySelector('app-period-switcher a')?.getAttribute('href')).toBe(
      '/clans/2PQ0LY/clan-games/2026-11',
    );

    await page.router.navigateByUrl('/clans/2PQ0LY/clan-games/2026-11');
    await page.settle();
    await page.respondAll({
      [`${CLAN}/clan-games?limit=100`]: events,
    });
    await page.respondAll({
      [`${CLAN}/clan-games/${NOVEMBER}`]: [
        result('Aurora', '#8YQ2PL', 1000, { targetStatus: 'reached' }),
        result('Kiesel', '#P2Y8GR', 450, { targetStatus: 'missed' }),
      ],
      [`${CLAN}/clan-games/${NOVEMBER}/days`]: {
        days: [{ day: 6, start: NOVEMBER, end: NOVEMBER, points: 1450 }],
        players: [],
      },
    });

    expect(page.text('app-period-switcher h2')).toBe('November 2026');
    expect(page.text('app-period-switcher .meta')).toBe('Ended on Nov 28');
    expect(page.texts('.pills app-pill')).toContain('1 missed');
    expect(page.texts('app-bar-chart tbody td')).toEqual(['0', '0', '0', '0', '0', '1,450']);
  });

  it('answers 404 for a month without Clan Games', async () => {
    const response: ResponseInit = { status: 200 };
    const page = await PageHarness.open('/clans/2PQ0LY/clan-games/2020-01', NOW, [
      { provide: RESPONSE_INIT, useValue: response },
    ]);
    await page.respondAll({ [CLAN]: clanResponse, [`${CLAN}/clan-games?limit=100`]: events });

    expect(page.text('h1')).toBe('No Clan Games in this month');
    expect(response.status).toBe(404);
    page.verify();
  });

  it('explains that no event was recorded yet', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/clan-games', NOW);
    await page.respondAll({
      [CLAN]: clanResponse,
      [`${CLAN}/clan-games?limit=100`]: { items: [], nextCursor: null },
    });

    expect(page.text('.empty')).toContain('No Clan Games recorded yet.');
    page.verify();
  });

  it('offers to try again when the events cannot be loaded', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/clan-games', NOW);
    await page.respond(CLAN, clanResponse);
    await page.fail(`${CLAN}/clan-games?limit=100`, 500);

    expect(page.text('app-error-state p')).toBe('The data could not be loaded.');
    page.find('app-error-state button').click();
    await page.settle();
    await page.respond(`${CLAN}/clan-games?limit=100`, events);
    expect(page.text('app-period-switcher h2')).toBe('December 2026');
  });
});
