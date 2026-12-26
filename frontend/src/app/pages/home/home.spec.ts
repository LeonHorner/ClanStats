import { Router } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { SearchEntry } from '../../core/history.logic';
import { HISTORY_STORAGE_KEY } from '../../core/visit-history';
import { PageHarness } from '../../testing/page-harness';

const clan = (name: string, tag: string, tracked = true) => ({
  name,
  tag,
  memberCount: tracked ? 42 : 0,
  badgeUrl: null,
  tracked,
});
const EXAMPLE = clan('Example Clan', '#2PQ0LY');
const RIVAL = clan('Rival Clan', '#9QGRJC');
const FORMER = clan('Former Clan', '#YYLQ2', false);

async function open(clans: object[] = [RIVAL, EXAMPLE]) {
  const page = await PageHarness.open('/', '2026-12-25T10:00:00Z');
  await page.respondAll({
    '/api/v1/clans?includeFormer=true': clans,
    '/api/v1/families': [{ id: 'example', name: 'Example Family', clans: [{ tag: '#2PQ0LY' }] }],
  });
  return page;
}

function remember(clans: string[], searches: SearchEntry[] = []) {
  localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify({ clans, searches }));
}

const stored = (): unknown => JSON.parse(localStorage.getItem(HISTORY_STORAGE_KEY) ?? 'null');

const player = (name: string, tag: string): SearchEntry => ({ kind: 'player', name, tag });

/** Answers the requests of the card of the example clan. */
async function answerCard(page: PageHarness, war: object | null, event: object | null) {
  await page.respondAll({
    '/api/v1/clans/2PQ0LY/wars?limit=1': { items: war ? [war] : [], nextCursor: null },
    '/api/v1/clans/2PQ0LY/clan-games?limit=1': { items: event ? [event] : [], nextCursor: null },
    '/api/v1/clans/2PQ0LY/donations': {
      from: '2026-12-01T00:00:00Z',
      to: '2026-12-25T10:00:00Z',
      members: [
        { name: 'Aurora', tag: '#8YQ2PL', donated: 1000, received: 5 },
        { name: 'Moosbart', tag: '#90LJQP', donated: 240, received: 5 },
      ],
    },
  });
}

/** The label, value and note of each value on the card, separated by spaces. */
const cardValues = (page: PageHarness): string[] =>
  Array.from(page.element.querySelectorAll('app-clan-card .value')).map((value) =>
    Array.from(value.children)
      .map((part) => part.textContent.replace(/\s+/g, ' ').trim())
      .filter((text) => text !== '')
      .join(' '),
  );

const war = {
  state: 'in_war',
  result: null,
  startTime: '2026-12-25T04:00:00Z',
  endTime: '2026-12-26T04:00:00Z',
  clan: { stars: 12 },
  opponent: { stars: 10 },
};
const event = { start: '2026-12-22T08:00:00Z', end: '2026-12-28T08:00:00Z', totalPoints: 31400 };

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
  beforeEach(() => {
    localStorage.clear();
  });
  afterEach(() => {
    vi.useRealTimers();
    localStorage.clear();
    document.documentElement.removeAttribute('data-returning');
  });

  it('shows the name and all clans on a first visit', async () => {
    const page = await open([FORMER, RIVAL, EXAMPLE]);

    expect(page.text('h1')).toBe('ClanStats');
    expect(page.texts('.tile-name')).toEqual(['Example Clan', 'Rival Clan', 'Former Clan']);
    expect(page.texts('.tile-note')).toEqual(['42 members', '42 members', 'No longer followed']);
    expect(page.find('.tile').getAttribute('href')).toBe('/clans/2PQ0LY');
    expect(page.texts('[aria-labelledby="home-families"] .row-name')).toEqual(['Example Family']);
  });

  it('shows matching clans instead of the page while searching', async () => {
    const page = await open([RIVAL, EXAMPLE, FORMER]);

    await type(page, '#clan-search', 'r c');

    expect(page.texts('[aria-labelledby="home-clans"] .row-name')).toEqual(['Former Clan']);
    expect(page.text('[aria-labelledby="home-clans"] .row-hint')).toBe('No longer followed');
    expect(page.text('[aria-labelledby="home-clans"] mark')).toBe('r C');
    expect(page.texts('.tile')).toEqual([]);

    page.find('.search-field .clear').click();
    await page.settle();
    expect(page.texts('.tile')).toHaveLength(3);
    expect(page.input('#clan-search').value).toBe('');
  });

  it('shows visited clans with their latest values and the other clans below', async () => {
    remember(['#2PQ0LY']);
    const page = await open([RIVAL, EXAMPLE, FORMER]);
    await answerCard(page, war, event);

    expect(page.text('h1')).toBe('ClanStats');
    expect(page.text('.hero-text')).toBe('Clan Games, wars and donations of your clan');
    expect(page.texts('[aria-labelledby="home-visited"] h3')).toEqual(['Example Clan']);
    expect(cardValues(page)).toEqual([
      'Clan war 12:10 Ends in 18 h',
      'Clan Games 31,400',
      'Donations 1,240 in December',
    ]);
    expect(page.find('app-clan-card app-progress-bar').getAttribute('aria-valuenow')).toBe('31400');
    expect(page.texts('[aria-labelledby="home-others"] .row-name')).toEqual([
      'Rival Clan',
      'Former Clan',
    ]);
    page.verify();
  });

  it.each([
    [{ ...war, state: 'preparation', startTime: '2026-12-25T19:30:00Z' }, 'Starts in 9 h'],
    [{ ...war, state: 'ended', result: 'win' }, 'Victory on Dec 26'],
    [{ ...war, state: 'ended', result: 'lose' }, 'Defeat on Dec 26'],
    [{ ...war, state: 'ended', result: 'tie' }, 'Draw on Dec 26'],
    [{ ...war, state: 'ended' }, 'Ended on Dec 26'],
  ])('says how far the war of a visited clan is (%#)', async (latest, text) => {
    remember(['#2PQ0LY']);
    const page = await open();
    await answerCard(page, latest, {
      ...event,
      start: '2026-11-22T08:00:00Z',
      end: '2026-11-28T08:00:00Z',
    });

    expect(cardValues(page).slice(0, 2)).toEqual([
      'Clan war 12:10 ' + text,
      'Clan Games 31,400 in November',
    ]);
  });

  it('says when a visited clan has no values or they were not loaded', async () => {
    remember(['#2PQ0LY']);
    const page = await open();
    await page.fail('/api/v1/clans/2PQ0LY/wars?limit=1', 500);
    await page.respond('/api/v1/clans/2PQ0LY/clan-games?limit=1', { items: [], nextCursor: null });

    expect(cardValues(page)).toEqual([
      'Clan war – Not loaded',
      'Clan Games – No data yet',
      'Donations Loading',
    ]);
  });

  it('shows three visited clans until all are asked for', async () => {
    const former = ['#U9C2', '#R2YQ', '#C2V9', '#G8P0'].map((tag) => clan('F' + tag, tag, false));
    remember(former.map(({ tag }) => tag));
    const page = await open(former);
    const names = () => page.texts('[aria-labelledby="home-visited"] .row-name');
    const more = page.find('[aria-labelledby="home-visited"] app-show-more button');
    expect(names()).toEqual(['F#U9C2', 'F#R2YQ', 'F#C2V9']);
    expect(more.textContent.trim()).toBe('Show all 4');

    more.click();
    await page.settle();
    expect(names()).toHaveLength(4);
    expect(more.textContent.trim()).toBe('Show fewer');
    expect(more.getAttribute('aria-expanded')).toBe('true');

    more.click();
    await page.settle();
    expect(names()).toHaveLength(3);
  });

  it('shows three searches until all are asked for', async () => {
    remember(
      [],
      ['#U9C2', '#R2YQ', '#C2V9', '#G8P0'].map((tag) => player('P' + tag, tag)),
    );
    const page = await open();
    const names = () => page.texts('[aria-labelledby="home-searches"] .row-name');
    const more = page.find('[aria-labelledby="home-searches"] app-show-more button');
    expect(names()).toEqual(['P#U9C2', 'P#R2YQ', 'P#C2V9']);
    expect(more.textContent.trim()).toBe('Show all 4');

    more.click();
    await page.settle();
    expect(names()).toHaveLength(4);
    expect(more.textContent.trim()).toBe('Show fewer');
  });

  it('offers no button when three entries are all there is', async () => {
    remember(['#YYLQ2'], [player('A', '#U9C2'), player('B', '#R2YQ'), player('C', '#C2V9')]);
    const page = await open([FORMER]);

    expect(page.texts('app-show-more')).toEqual([]);
  });

  it('lists a searched clan only once', async () => {
    remember(['#YYLQ2'], [{ kind: 'clan', name: 'Former Clan', tag: '#YYLQ2' }]);
    const page = await open([FORMER]);

    expect(page.texts('.row-name')).toEqual(['Former Clan', 'Example Family']);
    expect(page.element.querySelector('#home-searches')).toBeNull();
    expect(page.texts('.text-btn')).toEqual(['Clear']);
  });

  it('remembers an opened result as search', async () => {
    const page = await open();
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    await search(page, 'moos');
    await page.respond(SEARCH_MOOS, { items: [moosbart], nextCursor: null });
    page.find('[aria-labelledby="home-players"] a').click();
    await page.settle();

    expect(stored()).toEqual({ clans: [], searches: [player('Moosbart', '#90LJQP')] });
  });

  it('opens the only result with Enter', async () => {
    const page = await open();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const enter = () =>
      page.input('#clan-search').dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));

    await type(page, '#clan-search', 'clan');
    enter();
    expect(navigate).not.toHaveBeenCalled();

    await search(page, 'moos');
    enter();
    expect(navigate).not.toHaveBeenCalled();
    await page.respond(SEARCH_MOOS, { items: [moosbart], nextCursor: null });
    enter();

    expect(navigate).toHaveBeenCalledExactlyOnceWith('/players/90LJQP');
    expect(stored()).toEqual({ clans: [], searches: [player('Moosbart', '#90LJQP')] });
  });

  it('removes a single search', async () => {
    remember([], [player('Aurora', '#8YQ2PL'), player('Moosbart', '#90LJQP')]);
    const page = await open();

    const remove = page.find('[aria-labelledby="home-searches"] .clear');
    expect(remove.textContent.trim()).toBe('Remove Aurora');
    remove.click();
    await page.settle();

    expect(page.texts('[aria-labelledby="home-searches"] .row-name')).toEqual(['Moosbart']);
  });

  it('clears only the visited clans', async () => {
    remember(['#YYLQ2'], [player('Moosbart', '#90LJQP')]);
    const page = await open([FORMER]);

    page.find('#home-clear-visited').click();
    await page.settle();

    expect(page.element.querySelector('#home-visited')).toBeNull();
    expect(page.texts('[aria-labelledby="home-searches"] .row-name')).toEqual(['Moosbart']);
    expect(stored()).toEqual({ clans: [], searches: [player('Moosbart', '#90LJQP')] });
  });

  it('clears only the searches', async () => {
    remember(['#YYLQ2'], [player('Moosbart', '#90LJQP')]);
    const page = await open([FORMER]);

    page.find('#home-clear-searches').click();
    await page.settle();

    expect(page.element.querySelector('#home-searches')).toBeNull();
    expect(page.texts('[aria-labelledby="home-visited"] .row-name')).toEqual(['Former Clan']);
    expect(stored()).toEqual({ clans: ['#YYLQ2'], searches: [] });
  });

  it('shows the page of a first visit after both lists were cleared', async () => {
    remember(['#YYLQ2'], [player('Moosbart', '#90LJQP')]);
    const page = await open([FORMER]);

    page.find('#home-clear-visited').click();
    await page.settle();
    page.find('#home-clear-searches').click();
    await page.settle();

    expect(page.text('h1')).toBe('ClanStats');
    expect(page.texts('.tile-name')).toEqual(['Former Clan']);
    expect(stored()).toBeNull();
  });

  it('offers to try again when the clans fail to load', async () => {
    const page = await PageHarness.open('/', '2026-12-25T10:00:00Z');
    await page.fail('/api/v1/clans?includeFormer=true', 500);

    page.find('app-error-state button').click();
    await page.settle();
    await page.respond('/api/v1/clans?includeFormer=true', [EXAMPLE]);
    expect(page.texts('.tile-name')).toEqual(['Example Clan']);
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

  it('narrows the known players at once while the next answer loads', async () => {
    const page = await open();
    const names = () => page.texts('[aria-labelledby="home-players"] .row-name');
    await search(page, 'moos');
    await page.respond(SEARCH_MOOS, {
      items: [moosbart, { ...moosbart, name: 'Moosgeist', tag: '#8YQ2PL' }],
      nextCursor: null,
    });

    await search(page, 'moosb');
    expect(names()).toEqual(['Moosbart']);
    expect(page.element.querySelector('.search-note')).toBeNull();
    await page.respond(SEARCH_MOOS + 'b', { items: [moosbart], nextCursor: null });
    expect(names()).toEqual(['Moosbart']);
  });

  it('keeps showing the known players while it looks for more', async () => {
    const page = await open();
    const names = () => page.texts('[aria-labelledby="home-players"] .row-name');
    await search(page, 'moos');
    await page.respond(SEARCH_MOOS, { items: [moosbart], nextCursor: null });

    await search(page, 'moo');
    expect(names()).toEqual(['Moosbart']);
    expect(page.text('.search-note')).toBe('Searching players …');
    await page.respond('/api/v1/players?limit=50&query=moo', {
      items: [moosbart, { ...moosbart, name: 'Moorhuhn', tag: '#8YQ2PL' }],
      nextCursor: null,
    });
    expect(names()).toEqual(['Moosbart', 'Moorhuhn']);
  });

  it('offers to try again when the player search fails', async () => {
    const page = await open();

    await search(page, 'moos');
    await page.fail(SEARCH_MOOS, 500);

    expect(page.element.querySelector('.nothing')).toBeNull();
    page.find('.results app-error-state button').click();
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

    expect(page.text('.nothing h2')).toBe('Nothing found');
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
});

const SEARCH_MOOS = '/api/v1/players?limit=50&query=moos';
const moosbart = {
  name: 'Moosbart',
  tag: '#90LJQP',
  clan: { tag: '#2PQ0LY', name: 'Example Clan' },
};
