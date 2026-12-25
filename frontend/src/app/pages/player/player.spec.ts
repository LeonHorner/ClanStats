import { RESPONSE_INIT } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ClanContext } from '../../core/clan-context';
import { PageHarness } from '../../testing/page-harness';

const PLAYER = '/api/v1/players/90LJQP';

const event = (start: string, end: string, points: number, extra: object = {}) => ({
  clanName: 'Example Clan',
  clanTag: '#2PQ0LY',
  start,
  end,
  points,
  pointsCap: 4000,
  pointsPerDay: [],
  reachedCap: false,
  target: 1000,
  targetStatus: points >= 1000 ? 'reached' : 'missed',
  lateJoin: null,
  ...extra,
});

const newest = [
  event('2026-12-22T08:00:00Z', '2026-12-28T08:00:00Z', 330, {
    targetStatus: 'in_progress',
    lateJoin: { day: 3, joinedAt: '2026-12-24T12:00:00Z', remainingSeconds: 331_200 },
  }),
  event('2026-11-22T08:00:00Z', '2026-11-28T08:00:00Z', 1200),
];

async function open(events: object[] = newest) {
  const page = await PageHarness.open('/players/90LJQP', '2026-12-25T10:00:00Z');
  await page.respondAll({
    [PLAYER]: {
      tag: '#90LJQP',
      name: 'Moosbart',
      townHallLevel: 12,
      updatedAt: '2026-12-25T09:00:00Z',
      clan: {
        tag: '#2PQ0LY',
        name: 'Example Clan',
        role: 'member',
        joinedAt: '2026-12-24T12:00:00Z',
      },
    },
    [`${PLAYER}/clan-games?limit=100`]: {
      items: events,
      nextCursor: null,
    },
    [`${PLAYER}/wars?limit=10`]: { items: [], nextCursor: null },
    [`${PLAYER}/donations/history?interval=month`]: {
      from: '2026-01-01T00:00:00Z',
      to: '2026-12-25T10:00:00Z',
      interval: 'month',
      buckets: [
        { start: '2026-11-01T00:00:00Z', donated: 900, received: 700 },
        { start: '2026-12-01T00:00:00Z', donated: 450, received: 450 },
      ],
    },
    [`${PLAYER}/donations`]: {
      from: '2026-12-01T00:00:00Z',
      to: '2026-12-25T10:00:00Z',
      days: [
        { date: '2026-12-24', donated: 300, received: 100 },
        { date: '2026-12-25', donated: 150, received: 350 },
      ],
    },
  });
  return page;
}

describe('Player page', () => {
  it('shows the player with the clan and its navigation', async () => {
    const page = await open();

    expect(page.text('h1')).toBe('Moosbart');
    expect(document.title).toBe('Moosbart · ClanStats');
    expect(document.head.querySelector('meta[name="description"]')?.getAttribute('content')).toBe(
      'Clan Games, wars and donations of Moosbart (#90LJQP) in Example Clan.',
    );
    expect(page.text('.page-head .meta')).toBe('#90LJQP · Town Hall 12');
    expect(page.text('.profile')).toBe('Member in Example Clan since Dec 24, 2026');
    expect(TestBed.inject(ClanContext).clanTag()).toBe('#2PQ0LY');
    page.verify();
  });

  it('shows the current Clan Games with the late join and the earlier ones', async () => {
    const page = await open();

    expect(page.text('#player-clan-games')).toBe('Clan Games · December 2026');
    expect(page.text('[aria-labelledby="player-clan-games"] .number-lg')).toBe('330');
    expect(page.text('[aria-labelledby="player-clan-games"] app-target-status')).toBe('on the way');
    expect(page.text('[aria-labelledby="player-clan-games"] app-late-join-hint')).toBe(
      'Joined on day 3 · 3 days 20 h left then',
    );
    expect(page.texts('[aria-labelledby="player-earlier"] .row-name')).toEqual(['November 2026']);
    expect(page.texts('[aria-labelledby="player-earlier"] app-target-status')).toEqual(['reached']);
  });

  it('shows the total and the average of all events', async () => {
    const page = await open();

    expect(page.texts('[aria-labelledby="player-clan-games"] .kpi .number')).toEqual([
      '1,530',
      '765',
    ]);
  });

  it('lists a year of earlier events and all of them on request', async () => {
    const years = [2026, 2025].flatMap((year) =>
      Array.from(
        { length: 12 },
        (_, index) => `${String(year)}-${String(12 - index).padStart(2, '0')}`,
      ),
    );
    const page = await open(
      years.map((month) => event(month + '-22T08:00:00Z', month + '-28T08:00:00Z', 1200)),
    );
    const names = '[aria-labelledby="player-earlier"] .row-name';
    expect(page.texts(names)).toHaveLength(11);
    const button = page.find('[aria-labelledby="player-earlier"] button');
    expect(button.textContent.trim()).toBe('Show all 23');

    button.click();
    await page.settle();

    expect(page.texts(names)).toHaveLength(23);
    expect(page.element.querySelector('[aria-labelledby="player-earlier"] button')).toBeNull();
  });

  it('adds up the donations of the season', async () => {
    const page = await open();

    expect(page.texts('[aria-labelledby="player-donations"] .number')).toEqual(['450', '450']);
    expect(page.texts('[aria-labelledby="player-donations"] tbody td')).toEqual([
      '900',
      '700',
      '450',
      '450',
    ]);
    expect(page.text('[aria-labelledby="player-wars"] .empty')).toBe(
      'No wars recorded for this player yet.',
    );
  });

  it('answers 404 for an unknown player', async () => {
    const response: ResponseInit = { status: 200 };
    const page = await PageHarness.open('/players/QQQQQQ', '2026-12-25T10:00:00Z', [
      { provide: RESPONSE_INIT, useValue: response },
    ]);
    await page.fail('/api/v1/players/QQQQQQ', 404);

    expect(page.text('h1')).toBe('Player not found');
    expect(response.status).toBe(404);
  });
});
