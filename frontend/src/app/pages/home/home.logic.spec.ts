import { matchClans, matchMembers, parseTag } from './home.logic';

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

  describe('matchMembers', () => {
    const member = (name: string, tag: string) => ({
      name,
      tag,
      role: 'member',
      townHallLevel: 14,
      joinedAt: '2026-01-01T00:00:00Z',
    });
    const rosters = [
      {
        clan: clan('Example Clan', '#2PQ0LY'),
        members: [member('Moosbart', '#90LJQP'), member('Aurora', '#8YQ2PL')],
      },
      { clan: clan('Rival Clan', '#9QGRJC'), members: [member('Moorhuhn', '#QG2RJC')] },
    ];

    it('finds members of all clans by name or tag, ordered by name', () => {
      expect(matchMembers(rosters, 'moo').map((m) => [m.name, m.clanName])).toEqual([
        ['Moorhuhn', 'Rival Clan'],
        ['Moosbart', 'Example Clan'],
      ]);
      expect(matchMembers(rosters, '#8yq2').map((m) => m.tag)).toEqual(['#8YQ2PL']);
    });

    it('waits for two characters', () => {
      expect(matchMembers(rosters, ' m ')).toEqual([]);
      expect(matchMembers(rosters, ' au ').map((m) => m.name)).toEqual(['Aurora']);
    });
  });
});
