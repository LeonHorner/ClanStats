import { Router } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { PageHarness } from '../../testing/page-harness';

async function open(formerClans: object[] = []) {
  const page = await PageHarness.open('/', '2026-12-25T10:00:00Z');
  await page.respondAll({
    '/api/v1/clans?includeFormer=true': [
      { tag: '#9QGRJC', name: 'Rival Clan', memberCount: 38, badgeUrl: null, tracked: true },
      { tag: '#2PQ0LY', name: 'Example Clan', memberCount: 42, badgeUrl: null, tracked: true },
      ...formerClans,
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

/** Types a search text and lets the pause pass after which the server is asked. */
async function search(page: PageHarness, text: string) {
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
  const input = page.input('#clan-search');
  input.value = text;
  input.dispatchEvent(new Event('input'));
  TestBed.tick();
  await vi.advanceTimersByTimeAsync(250);
  vi.useRealTimers();
  await page.settle();
}

describe('Home page', () => {
  afterEach(() => vi.useRealTimers());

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

  it('finds a clan that is no longer followed and says so', async () => {
    const page = await open([
      { tag: '#YYLQ2', name: 'Former Clan', memberCount: 0, badgeUrl: null, tracked: false },
    ]);
    expect(page.texts('[aria-labelledby="home-clans"] .row-hint')).toEqual(['No longer followed']);

    await type(page, '#clan-search', 'former');

    expect(page.texts('[aria-labelledby="home-clans"] .row-name')).toEqual(['Former Clan']);
    expect(page.text('[aria-labelledby="home-clans"] a')).not.toContain('members');
    expect(
      page.element.querySelector('[aria-labelledby="home-clans"] a')?.getAttribute('href'),
    ).toBe('/clans/YYLQ2');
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

  it('finds players and names their clan', async () => {
    const page = await open();

    await search(page, 'moos');
    await page.respond(SEARCH_MOOS, { items: [moosbart], nextCursor: null });

    expect(page.texts('[aria-labelledby="home-players"] .row-name')).toEqual(['Moosbart']);
    expect(page.text('[aria-labelledby="home-players"] .row-sub')).toBe('Example Clan · #90LJQP');
    expect(
      page.element.querySelector('[aria-labelledby="home-players"] a')?.getAttribute('href'),
    ).toBe('/players/90LJQP');
    expect(page.element.querySelector('.search-note')).toBeNull();
    page.verify();
  });

  it('finds former members and says so', async () => {
    const page = await open();

    await search(page, 'moos');
    await page.respond(SEARCH_MOOS, { items: [{ ...moosbart, clan: null }], nextCursor: null });

    expect(page.text('[aria-labelledby="home-players"] .row-sub')).toBe('Former member · #90LJQP');
  });

  it('says when there are more players than shown', async () => {
    const page = await open();

    await search(page, 'moos');
    await page.respond(SEARCH_MOOS, { items: [moosbart], nextCursor: 'next' });

    expect(page.text('.search-note')).toBe(
      'There are more players. Type more of the name to find them.',
    );
  });

  it('asks the server only once typing pauses', async () => {
    const page = await open();

    await type(page, '#clan-search', 'mo');
    expect(page.text('.search-note')).toBe('Searching players …');
    await search(page, 'moos');

    await page.respond(SEARCH_MOOS, { items: [], nextCursor: null });
    page.verify();
  });

  it('offers to try again when the player search fails', async () => {
    const page = await open();

    await search(page, 'moos');
    await page.fail(SEARCH_MOOS, 500);

    expect(page.element.querySelector('[aria-labelledby="home-clans"] .empty')).toBeNull();
    page.find('[aria-labelledby="home-clans"] app-error-state button').click();
    await page.settle();
    await page.respond(SEARCH_MOOS, { items: [moosbart], nextCursor: null });
    expect(page.texts('[aria-labelledby="home-players"] .row-name')).toEqual(['Moosbart']);
  });

  it('says that players are searched while they load', async () => {
    const page = await open();

    await search(page, 'moos');

    expect(page.text('.search-note')).toBe('Searching players …');
    expect(page.text('#search-status')).toBe('Searching players …');
  });

  it('says when neither a clan nor a player matches', async () => {
    const page = await open();

    await search(page, 'moos');
    await page.respond(SEARCH_MOOS, { items: [], nextCursor: null });

    expect(page.text('.empty')).toBe(
      'No clan or player found. ClanStats shows only clans it follows or followed and their current and former members; check the name or tag.',
    );
    expect(page.text('#search-status')).toBe('No clan or player found.');
  });

  it('announces the number of matches to screen readers', async () => {
    const page = await open();
    const status = page.find('#search-status');
    expect(status.getAttribute('role')).toBe('status');
    expect(status.textContent.trim()).toBe('');

    await search(page, 'example');
    await page.respond('/api/v1/players?limit=50&query=example', { items: [], nextCursor: null });

    expect(page.find('#search-status')).toBe(status);
    expect(page.text('#search-status')).toBe('1 match');
  });

  it('announces an invalid tag as an error', async () => {
    const page = await open();

    await type(page, '#player-tag', 'Moosbart');
    page.element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await page.settle();

    expect(page.find('#player-tag-error').getAttribute('role')).toBe('alert');
  });
});

const SEARCH_MOOS = '/api/v1/players?limit=50&query=moos';
const moosbart = {
  name: 'Moosbart',
  tag: '#90LJQP',
  clan: { tag: '#2PQ0LY', name: 'Example Clan' },
};
