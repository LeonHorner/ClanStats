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
});
