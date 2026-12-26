import { SearchEntry } from '../../core/history.logic';
import {
  answers,
  clansExcept,
  matchClans,
  matchPlayers,
  playerSearchUrl,
  searchesWithout,
  splitMatch,
  visitedClans,
} from './home.logic';

const clan = (name: string, tag: string, tracked = true) => ({
  name,
  tag,
  memberCount: 40,
  badgeUrl: null,
  tracked,
});
const clans = [
  clan('Rival Clan', '#9QGRJC'),
  clan('Example Clan', '#2PQ0LY'),
  clan('Abend', '#PLRGY'),
];

describe('home logic', () => {
  it('lists all clans by name without a query', () => {
    expect(matchClans(clans, ' ').map((c) => c.name)).toEqual([
      'Abend',
      'Example Clan',
      'Rival Clan',
    ]);
  });

  it('lists clans that are no longer followed after the others', () => {
    const withFormer = [clan('Aaa Former', '#YYLQ2', false), ...clans];
    expect(matchClans(withFormer, '').map((c) => c.name)).toEqual([
      'Abend',
      'Example Clan',
      'Rival Clan',
      'Aaa Former',
    ]);
    expect(matchClans(withFormer, 'former').map((c) => c.name)).toEqual(['Aaa Former']);
  });

  it('finds clans by part of the name or the tag', () => {
    expect(matchClans(clans, 'exam').map((c) => c.name)).toEqual(['Example Clan']);
    expect(matchClans(clans, '#9qg').map((c) => c.name)).toEqual(['Rival Clan']);
    expect(matchClans(clans, 'clan').map((c) => c.name)).toEqual(['Example Clan', 'Rival Clan']);
  });

  it('lists visited clans in the order of the visits and skips unknown ones', () => {
    expect(visitedClans(clans, ['#PLRGY', '#QQQ', '#2PQ0LY']).map((c) => c.name)).toEqual([
      'Abend',
      'Example Clan',
    ]);
  });

  it('leaves out searched clans that are shown as visited', () => {
    const searches: SearchEntry[] = [
      { kind: 'clan', tag: '#9QGRJC', name: 'Rival Clan' },
      { kind: 'player', tag: '#9QGRJC', name: 'Same tag' },
      { kind: 'clan', tag: '#PLRGY', name: 'Abend' },
    ];
    expect(searchesWithout(searches, [clans[0], clans[1]]).map((s) => s.name)).toEqual([
      'Same tag',
      'Abend',
    ]);
  });

  it('lists the clans that were not visited', () => {
    expect(clansExcept(clans, ['#2PQ0LY']).map((c) => c.name)).toEqual(['Abend', 'Rival Clan']);
  });

  it.each([
    ['Ballista', 'ball', { before: '', match: 'Ball', after: 'ista' }],
    ['#90LJQP', ' 0lj ', { before: '#9', match: '0LJ', after: 'QP' }],
    ['Feuerball', 'BALL', { before: 'Feuer', match: 'ball', after: '' }],
    ['Moosbart', 'ball', { before: 'Moosbart', match: '', after: '' }],
  ])('splits %s around "%s"', (text, query, parts) => {
    expect(splitMatch(text, query)).toEqual(parts);
  });

  it('searches players from two characters on', () => {
    expect(playerSearchUrl(' m ')).toBeUndefined();
    expect(playerSearchUrl(' mo ')).toBe('/api/v1/players?limit=50&query=mo');
  });

  it('narrows an earlier answer by name or tag', () => {
    const players = [
      { name: 'Moosbart', tag: '#90LJQP', clan: null },
      { name: 'Mondlicht', tag: '#8YQ2PL', clan: null },
    ];
    const answer = { text: 'mo', players, complete: false };
    expect(matchPlayers(answer, ' MOOS ').map((p) => p.name)).toEqual(['Moosbart']);
    expect(matchPlayers(answer, '#8yq').map((p) => p.name)).toEqual(['Mondlicht']);
    expect(matchPlayers(undefined, 'moos')).toEqual([]);
  });

  it.each([
    ['mo', true, 'mo', true],
    ['Mo ', true, ' mOos', true],
    ['moos', true, 'mo', false],
    ['mo', false, 'moos', false],
  ])(
    'knows whether the answer for "%s" (complete: %s) covers "%s"',
    (text, complete, query, covers) => {
      expect(answers({ text, players: [], complete }, query)).toBe(covers);
    },
  );

  it('knows nothing without an answer', () => {
    expect(answers(undefined, 'mo')).toBe(false);
  });

  it('escapes the query of a player search', () => {
    expect(playerSearchUrl('#8YQ & co')).toBe('/api/v1/players?limit=50&query=%238YQ%20%26%20co');
  });
});
