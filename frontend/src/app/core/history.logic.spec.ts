import {
  EMPTY_HISTORY,
  HISTORY_LIMIT,
  SearchEntry,
  isEmpty,
  parseHistory,
  withClan,
  withSearch,
  withoutSearch,
} from './history.logic';

const player: SearchEntry = { kind: 'player', tag: '#90LJQP', name: 'Moosbart' };
const clan: SearchEntry = { kind: 'clan', tag: '#2PQ0LY', name: 'Example Clan' };

describe('visit history', () => {
  it('puts the latest visited clan first', () => {
    const history = withClan(withClan(EMPTY_HISTORY, '#2PQ0LY'), '#9QGRJC');
    expect(history.clans).toEqual(['#9QGRJC', '#2PQ0LY']);
  });

  it('moves a clan visited again to the front', () => {
    const history = { clans: ['#9QGRJC', '#2PQ0LY'], searches: [player] };
    expect(withClan(history, '#2PQ0LY')).toEqual({
      clans: ['#2PQ0LY', '#9QGRJC'],
      searches: [player],
    });
  });

  it('forgets the oldest clan beyond the limit', () => {
    const clans = Array.from({ length: HISTORY_LIMIT }, (_, index) => '#' + String(index));
    const history = withClan({ clans, searches: [] }, '#NEW');
    expect(history.clans).toHaveLength(HISTORY_LIMIT);
    expect(history.clans.at(0)).toBe('#NEW');
    expect(history.clans.at(-1)).toBe('#' + String(HISTORY_LIMIT - 2));
  });

  it('puts the latest search first and keeps each result once', () => {
    const history = { clans: ['#9QGRJC'], searches: [clan, player] };
    expect(withSearch(history, { ...player, name: 'Renamed' })).toEqual({
      clans: ['#9QGRJC'],
      searches: [{ ...player, name: 'Renamed' }, clan],
    });
  });

  it('forgets the oldest search beyond the limit', () => {
    const searches = Array.from({ length: HISTORY_LIMIT }, (_, index) => ({
      ...player,
      tag: '#' + String(index),
    }));
    const history = withSearch({ clans: [], searches }, clan);
    expect(history.searches).toHaveLength(HISTORY_LIMIT);
    expect(history.searches.at(0)).toEqual(clan);
  });

  it('removes only the given search', () => {
    const sameTag: SearchEntry = { ...clan, tag: player.tag };
    const history = { clans: ['#2PQ0LY'], searches: [player, sameTag, clan] };
    expect(withoutSearch(history, player)).toEqual({
      clans: ['#2PQ0LY'],
      searches: [sameTag, clan],
    });
  });

  it('is empty only without clans and searches', () => {
    expect(isEmpty(EMPTY_HISTORY)).toBe(true);
    expect(isEmpty({ clans: ['#2PQ0LY'], searches: [] })).toBe(false);
    expect(isEmpty({ clans: [], searches: [player] })).toBe(false);
  });

  it('reads what was stored', () => {
    const history = { clans: ['#2PQ0LY'], searches: [player, clan] };
    expect(parseHistory(JSON.stringify(history))).toEqual(history);
  });

  it.each([null, '', '{', 'null', '7', '[]', '{"clans":"#2PQ0LY","searches":{}}'])(
    'reads %s as an empty history',
    (text) => {
      expect(parseHistory(text)).toEqual(EMPTY_HISTORY);
    },
  );

  it('leaves out invalid entries', () => {
    const text = JSON.stringify({
      clans: ['#2PQ0LY', '../x', 5],
      searches: [
        player,
        null,
        { ...player, kind: 'war' },
        { ...player, tag: 'Moosbart' },
        { ...player, name: 5 },
      ],
    });
    expect(parseHistory(text)).toEqual({ clans: ['#2PQ0LY'], searches: [player] });
  });

  it('reads no more entries than the limit', () => {
    const text = JSON.stringify({
      clans: Array.from({ length: HISTORY_LIMIT + 1 }, () => '#2PQ0LY'),
      searches: Array.from({ length: HISTORY_LIMIT + 1 }, () => player),
    });
    expect(parseHistory(text).clans).toHaveLength(HISTORY_LIMIT);
    expect(parseHistory(text).searches).toHaveLength(HISTORY_LIMIT);
  });
});
