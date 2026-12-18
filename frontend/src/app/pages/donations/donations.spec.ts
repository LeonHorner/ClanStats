import { PageHarness, clanResponse } from '../../testing/page-harness';

const CLAN = '/api/v1/clans/2PQ0LY';
const DECEMBER = '2026-12-01T00:00:00Z';
const NOVEMBER = '2026-11-01T00:00:00Z';
const seasons = [
  { start: NOVEMBER, end: DECEMBER },
  { start: DECEMBER, end: null },
];
const members = [
  { name: 'Kiesel', tag: '#P2Y8GR', donated: 640, received: 1310 },
  { name: 'Aurora', tag: '#8YQ2PL', donated: 2140, received: 980 },
];

describe('Donations page', () => {
  it('shows the running season with totals, weeks and members', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/donations', '2026-12-15T10:00:00Z');
    await page.respondAll({ [CLAN]: clanResponse, [`${CLAN}/donations/seasons`]: seasons });
    await page.respondAll({
      [`${CLAN}/donations?from=2026-12-01T00%3A00%3A00Z`]: {
        from: DECEMBER,
        to: '2026-12-15T10:00:00Z',
        members,
      },
      [`${CLAN}/donations/history?interval=week&from=2026-12-01T00%3A00%3A00Z`]: {
        from: DECEMBER,
        to: '2026-12-15T10:00:00Z',
        interval: 'week',
        buckets: [
          { start: '2026-11-30T00:00:00Z', donated: 1500, received: 1200 },
          { start: '2026-12-07T00:00:00Z', donated: 900, received: 700 },
          { start: '2026-12-14T00:00:00Z', donated: 380, received: 390 },
        ],
      },
    });

    expect(page.text('app-period-switcher h2')).toBe('December 2026');
    expect(page.text('app-period-switcher .meta')).toBe('Running since Dec 1');
    expect(page.texts('.kpi .number')).toEqual(['2,780', '2,290']);
    expect(page.text('#donation-weeks-heading')).toBe('Troops donated per week');
    expect(page.texts('app-bar-chart tbody td')).toEqual(['1,500', '900', '380']);
    expect(page.texts('.table tbody a')).toEqual(['Aurora', 'Kiesel']);
    expect(page.element.querySelector('app-period-switcher a')?.getAttribute('href')).toBe(
      '/clans/2PQ0LY/donations/2026-11',
    );
    page.verify();
  });

  it('asks for the whole period of an ended season', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/donations/2026-11', '2026-12-15T10:00:00Z');
    await page.respondAll({ [CLAN]: clanResponse, [`${CLAN}/donations/seasons`]: seasons });
    const range = 'from=2026-11-01T00%3A00%3A00Z&to=2026-12-01T00%3A00%3A00Z';
    await page.respondAll({
      [`${CLAN}/donations?${range}`]: { from: NOVEMBER, to: DECEMBER, members: [] },
      [`${CLAN}/donations/history?interval=week&${range}`]: {
        from: NOVEMBER,
        to: DECEMBER,
        interval: 'week',
        buckets: [],
      },
    });

    expect(page.text('app-period-switcher .meta')).toBe('Nov 1 – 30');
    expect(page.text('.empty')).toBe('No donations recorded in this season yet.');
    page.verify();
  });

  it('shows the weeks only once there are two to compare', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/donations', '2026-12-03T10:00:00Z');
    await page.respondAll({ [CLAN]: clanResponse, [`${CLAN}/donations/seasons`]: seasons });
    await page.respondAll({
      [`${CLAN}/donations?from=2026-12-01T00%3A00%3A00Z`]: {
        from: DECEMBER,
        to: '2026-12-03T10:00:00Z',
        members,
      },
      [`${CLAN}/donations/history?interval=week&from=2026-12-01T00%3A00%3A00Z`]: {
        from: DECEMBER,
        to: '2026-12-03T10:00:00Z',
        interval: 'week',
        buckets: [{ start: '2026-11-30T00:00:00Z', donated: 1500, received: 1200 }],
      },
    });

    expect(page.texts('.kpi .number')).toEqual(['2,780', '2,290']);
    expect(page.element.querySelector('app-bar-chart')).toBeNull();
    expect(page.element.querySelector('#donation-weeks-heading')).toBeNull();
    page.verify();
  });
});
