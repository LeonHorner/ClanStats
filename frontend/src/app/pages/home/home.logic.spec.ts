import { matchClans, parseTag, playerSearchUrl } from './home.logic';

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

  it('reads a tag typed with or without hash and spaces', () => {
    expect(parseTag(' #90ljqp ')).toBe('#90LJQP');
    expect(parseTag('90LJQP')).toBe('#90LJQP');
  });

  it('rejects text that is no tag', () => {
    expect(parseTag('Moosbart')).toBeNull();
    expect(parseTag('')).toBeNull();
  });

  it('searches players from two characters on', () => {
    expect(playerSearchUrl(' m ')).toBeUndefined();
    expect(playerSearchUrl(' mo ')).toBe('/api/v1/players?limit=50&query=mo');
  });

  it('escapes the query of a player search', () => {
    expect(playerSearchUrl('#8YQ & co')).toBe('/api/v1/players?limit=50&query=%238YQ%20%26%20co');
  });
});
