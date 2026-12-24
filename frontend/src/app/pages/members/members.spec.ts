import { PageHarness, clanResponse } from '../../testing/page-harness';

const CLAN = '/api/v1/clans/2PQ0LY';
const member = (name: string, tag: string, role: string) => ({
  name,
  tag,
  role,
  townHallLevel: 15,
  joinedAt: '2026-03-04T10:00:00Z',
});

describe('Members page', () => {
  async function open() {
    const page = await PageHarness.open('/clans/2PQ0LY/members', '2026-12-15T10:00:00Z');
    await page.respondAll({
      [CLAN]: clanResponse,
      [`${CLAN}/members`]: [
        member('Kiesel', '#P2Y8GR', 'elder'),
        member('Aurora', '#8YQ2PL', 'leader'),
      ],
      [`${CLAN}/donations`]: {
        from: '2026-12-01T00:00:00Z',
        to: '2026-12-15T10:00:00Z',
        members: [{ name: 'Aurora', tag: '#8YQ2PL', donated: 2140, received: 980 }],
      },
    });
    return page;
  }

  it('lists the members by role with their details', async () => {
    const page = await open();

    expect(page.text('.card-head .meta')).toBe('2 members');
    const cells = Array.from(page.element.querySelectorAll('.table tbody tr')).map((row) =>
      Array.from(row.querySelectorAll('td')).map((cell) => cell.textContent.trim()),
    );
    expect(cells).toEqual([
      ['Aurora', 'Leader', '15', 'Mar 4, 2026', '2,140', '#8YQ2PL'],
      ['Kiesel', 'Elder', '15', 'Mar 4, 2026', '0', '#P2Y8GR'],
    ]);
  });

  it('finds members by name and explains an empty result', async () => {
    const page = await open();
    const input = page.input('input');

    input.value = 'kies';
    input.dispatchEvent(new Event('input'));
    await page.settle();
    expect(page.texts('.table tbody a')).toEqual(['Kiesel']);

    input.value = 'nobody';
    input.dispatchEvent(new Event('input'));
    await page.settle();
    expect(page.text('.empty')).toBe('Nobody found. Check the spelling or search for the tag.');
  });

  it('shows a clan that is no longer followed without known members', async () => {
    const page = await PageHarness.open('/clans/2PQ0LY/members', '2026-12-15T10:00:00Z');
    await page.respondAll({
      [CLAN]: { ...clanResponse, tracked: false, formerlyTracked: true },
      [`${CLAN}/members`]: [],
      [`${CLAN}/donations`]: {
        from: '2026-12-01T00:00:00Z',
        to: '2026-12-15T10:00:00Z',
        members: [],
      },
    });

    expect(page.text('app-clan-head app-pill')).toBe('No longer followed');
    expect(page.text('.empty')).toBe('No current members are known for this clan.');
  });

  it('does not mark a followed clan', async () => {
    const page = await open();

    expect(page.element.querySelector('app-clan-head app-pill')).toBeNull();
  });

  it('sorts the table by a column', async () => {
    const page = await open();
    const header = () => page.find('th[aria-sort]');
    expect(header().textContent.trim()).toContain('Role');
    expect(header().getAttribute('aria-sort')).toBe('ascending');

    const donated = Array.from(page.element.querySelectorAll<HTMLButtonElement>('th button')).find(
      (button) => button.textContent.includes('Donated'),
    );
    donated?.click();
    await page.settle();
    expect(header().textContent.trim()).toContain('Donated this season');
    expect(header().getAttribute('aria-sort')).toBe('descending');
    expect(page.texts('.table tbody a')).toEqual(['Aurora', 'Kiesel']);

    donated?.click();
    await page.settle();
    expect(header().getAttribute('aria-sort')).toBe('ascending');
    expect(page.texts('.table tbody a')).toEqual(['Kiesel', 'Aurora']);
  });
});
