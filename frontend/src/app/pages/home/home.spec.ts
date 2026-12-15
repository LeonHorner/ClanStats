import { Router } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { PageHarness } from '../../testing/page-harness';

async function open() {
  const page = await PageHarness.open('/', '2026-12-25T10:00:00Z');
  await page.respondAll({
    '/api/v1/clans': [
      { tag: '#9QGRJC', name: 'Rival Clan', memberCount: 38, badgeUrl: null },
      { tag: '#2PQ0LY', name: 'Example Clan', memberCount: 42, badgeUrl: null },
    ],
    '/api/v1/families': [{ id: 'example', name: 'Example Family', clans: [{ tag: '#2PQ0LY' }] }],
  });
  return page;
}

async function type(page: PageHarness, selector: string, value: string, event = 'input') {
  const input = page.input(selector);
  input.value = value;
  input.dispatchEvent(new Event(event));
  await page.settle();
}

describe('Home page', () => {
  it('lists the clans and finds them by name', async () => {
    const page = await open();
    expect(page.texts('[aria-labelledby="home-clans"] .row-name')).toEqual([
      'Example Clan',
      'Rival Clan',
    ]);

    await type(page, '#clan-search', 'riv');

    expect(page.texts('[aria-labelledby="home-clans"] .row-name')).toEqual(['Rival Clan']);
    expect(
      page.element.querySelector('[aria-labelledby="home-clans"] a')?.getAttribute('href'),
    ).toBe('/clans/9QGRJC');
    expect(page.texts('[aria-labelledby="home-families"] .row-name')).toEqual(['Example Family']);
  });

  it('opens a player by tag', async () => {
    const page = await open();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    await type(page, '#player-tag', ' #90ljqp ');
    page.element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await page.settle();

    expect(navigate).toHaveBeenCalledWith('/players/90LJQP');
  });

  it('explains a tag that is not one', async () => {
    const page = await open();

    await type(page, '#player-tag', 'Moosbart');
    page.element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await page.settle();

    expect(page.text('#player-tag-error')).toContain('This is not a player tag.');
    expect(page.element.querySelector('#player-tag')?.getAttribute('aria-invalid')).toBe('true');
  });
});
