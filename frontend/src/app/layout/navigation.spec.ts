import { NavItem, clanNavigation, isCurrent } from './navigation';

describe('clanNavigation', () => {
  const navigation = clanNavigation('#2pq0ly');
  const item = (items: readonly NavItem[], id: string): NavItem => {
    const found = items.find((candidate) => candidate.id === id);
    if (!found) {
      throw new Error('missing item ' + id);
    }
    return found;
  };

  it('offers five destinations on phones', () => {
    expect(navigation.phone.map((i) => i.id)).toEqual([
      'overview',
      'clan-games',
      'wars',
      'donations',
      'members',
    ]);
  });

  it('gives the league and Raid Weekends their own destinations on desktops', () => {
    expect(navigation.desktop.map((i) => i.id)).toEqual([
      'overview',
      'clan-games',
      'wars',
      'war-league',
      'raid-weekends',
      'donations',
      'members',
    ]);
  });

  it("adds the clan's family on desktops", () => {
    const withFamily = clanNavigation('#2PQ0LY', 'example-family');

    expect(withFamily.phone.map((i) => i.id)).not.toContain('family');
    expect(withFamily.desktop.at(-1)).toEqual({
      id: 'family',
      label: 'Clan family',
      icon: 'family',
      path: '/families/example-family',
      alsoFor: [],
      exact: false,
    });
  });

  const summary = (items: readonly NavItem[]) =>
    items.map(({ label, icon, path, alsoFor, exact }) => ({ label, icon, path, alsoFor, exact }));

  it('describes every phone destination', () => {
    expect(summary(navigation.phone)).toEqual([
      { label: 'Overview', icon: 'home', path: '/clans/2PQ0LY', alsoFor: [], exact: true },
      {
        label: 'Clan Games',
        icon: 'trophy',
        path: '/clans/2PQ0LY/clan-games',
        alsoFor: [],
        exact: false,
      },
      {
        label: 'War',
        icon: 'swords',
        path: '/clans/2PQ0LY/wars',
        alsoFor: ['/clans/2PQ0LY/war-league', '/clans/2PQ0LY/raid-weekends'],
        exact: false,
      },
      {
        label: 'Donations',
        icon: 'gift',
        path: '/clans/2PQ0LY/donations',
        alsoFor: [],
        exact: false,
      },
      {
        label: 'Members',
        icon: 'people',
        path: '/clans/2PQ0LY/members',
        alsoFor: [],
        exact: false,
      },
    ]);
  });

  it('describes the desktop destinations that differ from the phone', () => {
    expect(summary(navigation.desktop.slice(2, 5))).toEqual([
      { label: 'Clan war', icon: 'swords', path: '/clans/2PQ0LY/wars', alsoFor: [], exact: false },
      {
        label: 'Clan War League',
        icon: 'league',
        path: '/clans/2PQ0LY/war-league',
        alsoFor: [],
        exact: false,
      },
      {
        label: 'Raid Weekends',
        icon: 'castle',
        path: '/clans/2PQ0LY/raid-weekends',
        alsoFor: [],
        exact: false,
      },
    ]);
  });

  describe('isCurrent', () => {
    it('marks the overview only on the clan page itself', () => {
      const overview = item(navigation.phone, 'overview');
      expect(isCurrent(overview, '/clans/2PQ0LY')).toBe(true);
      expect(isCurrent(overview, '/clans/2PQ0LY/')).toBe(true);
      expect(isCurrent(overview, '/clans/2PQ0LY//')).toBe(true);
      expect(isCurrent(overview, '/clans/2PQ0LY?tab=1')).toBe(true);
      expect(isCurrent(overview, '/clans/2PQ0LY/members')).toBe(false);
    });

    it('marks a section on its pages below', () => {
      const clanGames = item(navigation.phone, 'clan-games');
      expect(isCurrent(clanGames, '/clans/2PQ0LY/clan-games')).toBe(true);
      expect(isCurrent(clanGames, '/clans/2PQ0LY/clan-games/2026-12-22T08:00:00Z')).toBe(true);
      expect(isCurrent(clanGames, '/clans/2PQ0LY/clan-gamesx')).toBe(false);
    });

    it('marks the phone war tab for the league and Raid Weekends', () => {
      const war = item(navigation.phone, 'wars');
      expect(isCurrent(war, '/clans/2PQ0LY/war-league/2026-12')).toBe(true);
      expect(isCurrent(war, '/clans/2PQ0LY/raid-weekends')).toBe(true);
    });

    it('keeps the desktop war entry to wars only', () => {
      expect(isCurrent(item(navigation.desktop, 'wars'), '/clans/2PQ0LY/war-league')).toBe(false);
    });
  });
});
