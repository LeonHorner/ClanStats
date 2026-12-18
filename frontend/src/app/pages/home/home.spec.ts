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

  it('finds members of the clans', async () => {
    const page = await open();

    await type(page, '#clan-search', 'moos');
    await page.respondAll({
      '/api/v1/clans/9QGRJC/members': [],
      '/api/v1/clans/2PQ0LY/members': [
        {
          name: 'Moosbart',
          tag: '#90LJQP',
          role: 'member',
          townHallLevel: 12,
          joinedAt: '2026-12-24T12:00:00Z',
        },
      ],
    });

    expect(page.texts('[aria-labelledby="home-members"] .row-name')).toEqual(['Moosbart']);
    expect(page.text('[aria-labelledby="home-members"] .row-sub')).toBe('Example Clan · #90LJQP');
    expect(
      page.element.querySelector('[aria-labelledby="home-members"] a')?.getAttribute('href'),
    ).toBe('/players/90LJQP');
    page.verify();
  });

  it('searches the members of the clans that loaded when one clan fails', async () => {
    const page = await open();

    await type(page, '#clan-search', 'moos');
    await page.fail('/api/v1/clans/9QGRJC/members', 500);
    await page.respond('/api/v1/clans/2PQ0LY/members', [moosbart]);

    expect(page.texts('[aria-labelledby="home-members"] .row-name')).toEqual(['Moosbart']);
    expect(page.text('.search-note')).toBe('The members of some clans could not be searched.');
    page.verify();
  });

  it('says that members are searched while they load', async () => {
    const page = await open();

    await type(page, '#clan-search', 'moos');

    expect(page.text('.search-note')).toBe('Searching members …');
    expect(page.text('#search-status')).toBe('Searching members …');
  });

  it('says when neither a clan nor a member matches', async () => {
    const page = await open();

    await type(page, '#clan-search', 'zzz');
    await page.respondAll({
      '/api/v1/clans/9QGRJC/members': [],
      '/api/v1/clans/2PQ0LY/members': [moosbart],
    });

    expect(page.text('.empty')).toBe(
      'No clan or member found. ClanStats shows only the clans it follows; check the name or tag.',
    );
    expect(page.text('#search-status')).toBe('No clan or member found.');
  });

  it('announces the number of matches to screen readers', async () => {
    const page = await open();
    const status = page.find('#search-status');
    expect(status.getAttribute('role')).toBe('status');
    expect(status.textContent.trim()).toBe('');

    await type(page, '#clan-search', 'example');
    await page.respondAll({
      '/api/v1/clans/9QGRJC/members': [],
      '/api/v1/clans/2PQ0LY/members': [moosbart],
    });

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

const moosbart = {
  name: 'Moosbart',
  tag: '#90LJQP',
  role: 'member',
  townHallLevel: 12,
  joinedAt: '2026-12-24T12:00:00Z',
};
