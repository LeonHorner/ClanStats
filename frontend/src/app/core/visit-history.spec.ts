import { PLATFORM_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SearchEntry } from './history.logic';
import { HISTORY_STORAGE_KEY, VisitHistoryStore } from './visit-history';

const player: SearchEntry = { kind: 'player', tag: '#90LJQP', name: 'Moosbart' };

describe('VisitHistoryStore', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-returning');
  });
  afterEach(() => {
    vi.restoreAllMocks();
    localStorage.clear();
    document.documentElement.removeAttribute('data-returning');
  });

  it('shows the stored history once it is loaded', () => {
    localStorage.setItem(HISTORY_STORAGE_KEY, '{"clans":["#2PQ0LY"],"searches":[]}');
    const store = TestBed.inject(VisitHistoryStore);
    expect(store.empty()).toBe(true);

    store.load();

    expect(store.clans()).toEqual(['#2PQ0LY']);
    expect(document.documentElement.hasAttribute('data-returning')).toBe(true);
  });

  it('adds to what another tab stored', () => {
    const store = TestBed.inject(VisitHistoryStore);
    store.load();
    localStorage.setItem(HISTORY_STORAGE_KEY, '{"clans":["#2PQ0LY"],"searches":[]}');

    store.visitClan('#9QGRJC');
    store.addSearch(player);

    expect(JSON.parse(localStorage.getItem(HISTORY_STORAGE_KEY) ?? '')).toEqual({
      clans: ['#9QGRJC', '#2PQ0LY'],
      searches: [player],
    });
  });

  it('leaves nothing behind when the last entry is removed or the last list cleared', () => {
    const store = TestBed.inject(VisitHistoryStore);
    store.addSearch(player);
    store.removeSearch(player);
    expect(localStorage.getItem(HISTORY_STORAGE_KEY)).toBeNull();

    store.visitClan('#2PQ0LY');
    store.addSearch(player);
    store.clearClans();
    expect(store.clans()).toEqual([]);
    expect(store.searches()).toEqual([player]);

    store.visitClan('#2PQ0LY');
    store.clearSearches();
    expect(store.clans()).toEqual(['#2PQ0LY']);
    expect(store.searches()).toEqual([]);

    store.clearClans();
    expect(localStorage.getItem(HISTORY_STORAGE_KEY)).toBeNull();
    expect(store.empty()).toBe(true);
    expect(document.documentElement.hasAttribute('data-returning')).toBe(false);
  });

  it('remembers for this visit when storage is disabled', () => {
    const disabled = () => {
      throw new Error('disabled');
    };
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(disabled);
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(disabled);
    vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const store = TestBed.inject(VisitHistoryStore);

    store.load();
    store.visitClan('#2PQ0LY');
    store.visitClan('#9QGRJC');

    expect(store.clans()).toEqual(['#9QGRJC', '#2PQ0LY']);
  });

  it('remembers nothing on the server', () => {
    TestBed.configureTestingModule({ providers: [{ provide: PLATFORM_ID, useValue: 'server' }] });
    const store = TestBed.inject(VisitHistoryStore);

    store.visitClan('#2PQ0LY');
    store.load();

    expect(store.empty()).toBe(true);
    expect(localStorage.getItem(HISTORY_STORAGE_KEY)).toBeNull();
  });
});
