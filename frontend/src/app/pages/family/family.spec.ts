import { RESPONSE_INIT } from '@angular/core';
import { PageHarness } from '../../testing/page-harness';

const FAMILY = '/api/v1/families/example';

describe('Family page', () => {
  it('lists the clans and the history oldest first', async () => {
    const page = await PageHarness.open('/families/example', '2026-12-25T10:00:00Z');
    await page.respondAll({
      [FAMILY]: {
        id: 'example',
        name: 'Example Family',
        clans: [
          { tag: '#2PQ0LY', name: 'Example Clan', memberCount: 42, badgeUrl: null },
          { tag: '#9QGRJC', name: null, memberCount: null, badgeUrl: null },
        ],
      },
      [`${FAMILY}/history`]: {
        clanGames: [
          {
            eventStart: '2026-12-22T08:00:00Z',
            eventEnd: '2026-12-28T08:00:00Z',
            participants: 80,
            playersAtCap: 3,
            totalPoints: 90_000,
          },
          {
            eventStart: '2026-11-22T08:00:00Z',
            eventEnd: '2026-11-28T08:00:00Z',
            participants: 75,
            playersAtCap: 2,
            totalPoints: 80_000,
          },
        ],
        members: [
          { month: '2026-12', members: 84, clans: [] },
          { month: '2026-11', members: 80, clans: [] },
        ],
        wars: [{ month: '2026-12', wars: 6, wins: 4, losses: 2, ties: 0 }],
      },
    });

    expect(page.text('h1')).toBe('Example Family');
    expect(page.text('.page-head .meta')).toBe('Clan family · 2 clans');
    expect(page.texts('.list .row-name')).toEqual(['Example Clan', '#9QGRJC']);
    expect(page.element.querySelector('.list a')?.getAttribute('href')).toBe('/clans/2PQ0LY');
    expect(page.texts('[aria-labelledby="family-clan-games"] tbody th')).toEqual([
      'November 2026',
      'December 2026',
    ]);
    expect(page.texts('[aria-labelledby="family-members"] tbody td')).toEqual(['80', '84']);
    expect(page.texts('[aria-labelledby="family-wars"] thead th')).toEqual([
      'Victories',
      'Draws',
      'Defeats',
    ]);
    expect(page.texts('[aria-labelledby="family-wars"] tbody td')).toEqual(['4', '0', '2']);
    page.verify();
  });

  it('answers 404 for an unknown family', async () => {
    const response: ResponseInit = { status: 200 };
    const page = await PageHarness.open('/families/nobody', '2026-12-25T10:00:00Z', [
      { provide: RESPONSE_INIT, useValue: response },
    ]);
    await page.fail('/api/v1/families/nobody', 404);

    expect(page.text('h1')).toBe('Clan family not found');
    expect(response.status).toBe(404);
  });
});
