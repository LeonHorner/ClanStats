import { ApiType } from '../../api/api';
import { PageHarness, clanResponse } from '../../testing/page-harness';

type War = ApiType<'WarResponse'>;

const CLAN = '/api/v1/clans/2PQ0LY';
const CURRENT = '2026-12-14T08:00:00Z';
const EARLIER = '2026-12-10T08:00:00Z';

const war = (preparationStartTime: string, extra: Partial<War> = {}): War => ({
  attacksPerMember: 2,
  teamSize: 2,
  state: 'in_war',
  result: null,
  preparationStartTime,
  startTime: '2026-12-15T08:00:00Z',
  endTime: '2026-12-16T08:00:00Z',
  clan: { name: 'Example Clan', tag: '#2PQ0LY', stars: 4, destruction: 78.4, badgeUrl: null },
  opponent: { name: 'Rival Clan', tag: '#9QGRJC', stars: 3, destruction: 70.1, badgeUrl: null },
  league: null,
  ...extra,
});

const participants = [
  {
    name: 'Aurora',
    tag: '#8YQ2PL',
    side: 'clan',
    mapPosition: 1,
    townHallLevel: 16,
    attacks: [{ defenderTag: '#9RJ2', stars: 3, destruction: 100, order: 1, durationSeconds: 90 }],
  },
  { name: 'Kiesel', tag: '#P2Y8GR', side: 'clan', mapPosition: 2, townHallLevel: 14, attacks: [] },
  { name: 'Riese', tag: '#9RJ2', side: 'opponent', mapPosition: 1, townHallLevel: 16, attacks: [] },
];

const list = {
  items: [
    war(CURRENT),
    war(EARLIER, {
      state: 'ended',
      result: 'win',
      endTime: '2026-12-12T08:00:00Z',
      opponent: { name: 'Old Rival', tag: '#QQ2RJC', stars: 1, destruction: 30, badgeUrl: null },
    }),
  ],
  nextCursor: null,
};

async function open(url: string) {
  const page = await PageHarness.open(url, '2026-12-15T20:48:00Z');
  await page.respondAll({ [CLAN]: clanResponse, [`${CLAN}/wars?limit=100`]: list });
  return page;
}

describe('Wars page', () => {
  it('shows the running war with its countdown and score', async () => {
    const page = await open('/clans/2PQ0LY/wars');
    await page.respond(`${CLAN}/wars/${CURRENT}`, { war: list.items[0], participants });

    expect(page.text('#war-heading')).toBe('Battle day');
    expect(page.text('app-period-switcher .meta')).toBe('Ends in 11 h 12 min');
    expect(page.texts('.duel-clan')).toEqual(['Example Clan', 'Rival Clan']);
    expect(page.texts('.score-number')).toEqual(['4', '3']);
    expect(page.texts('.duel-destruction')).toEqual(['78.4%', '70.1%']);
    expect(page.text('.duel-attacks .number')).toBe('1 of 4');
    page.verify();
  });

  it('shows every attack and the open ones', async () => {
    const page = await open('/clans/2PQ0LY/wars');
    await page.respond(`${CLAN}/wars/${CURRENT}`, { war: list.items[0], participants });

    const rows = Array.from(page.element.querySelectorAll('.table tbody tr'));
    expect(rows.map((row) => row.querySelector('a')?.textContent)).toEqual(['Aurora', 'Kiesel']);
    expect(
      Array.from(rows[1].querySelectorAll('app-attack-slot')).map((slot) => slot.textContent),
    ).toEqual(['open', 'open']);
    expect(rows[0].querySelector('app-attack-slot')?.textContent).toContain('100%');
    expect(rows[0].querySelector('app-attack-slot .target')?.textContent.trim()).toBe('→ 1');
  });

  it('shows an earlier war with its result and missed attacks', async () => {
    const page = await open(`/clans/2PQ0LY/wars/${EARLIER}`);
    await page.respond(`${CLAN}/wars/${EARLIER}`, { war: list.items[1], participants });

    expect(page.text('app-period-switcher .meta')).toBe('Ended on Dec 12');
    expect(page.text('#war-heading')).toBe('Victory');
    expect(page.texts('.table app-attack-slot.is-missed')).toEqual(['missed', 'missed', 'missed']);
    expect(page.element.querySelector('app-period-switcher a')?.getAttribute('href')).toBe(
      `/clans/2PQ0LY/wars/${CURRENT}`,
    );
  });

  it('switches between the war views on phones', async () => {
    const page = await open('/clans/2PQ0LY/wars');
    await page.respond(`${CLAN}/wars/${CURRENT}`, { war: list.items[0], participants });

    expect(page.texts('app-war-tabs a')).toEqual(['War', 'League', 'Raids']);
    expect(page.text('app-war-tabs a[aria-current="page"]')).toBe('War');
  });
});
