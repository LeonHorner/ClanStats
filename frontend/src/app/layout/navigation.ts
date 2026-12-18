import { tagPath } from '../core/clan-tag';
import { withoutTrailingSlashes } from '../core/api-paths';
import type { IconName } from '../ui/icon';

/** A destination in the main navigation. */
export interface NavItem {
  readonly id: string;
  readonly label: string;
  readonly icon: IconName;
  /** Router path of the destination. */
  readonly path: string;
  /** Further paths under which the item counts as the current page. */
  readonly alsoFor: readonly string[];
  /** Whether only the path itself is the item's page, not the pages below it. */
  readonly exact: boolean;
}

/** Navigation of a clan's pages: a compact set for the phone tab bar, a full set for the sidebar. */
export interface ClanNavigation {
  readonly phone: readonly NavItem[];
  readonly desktop: readonly NavItem[];
}

/** The navigation of a tracked clan, with its family if it belongs to one. */
export function clanNavigation(clanTag: string, familyId: string | null = null): ClanNavigation {
  const base = '/clans/' + tagPath(clanTag);
  const item = (
    id: string,
    label: string,
    icon: IconName,
    path: string,
    alsoFor: readonly string[] = [],
  ): NavItem => ({
    id,
    label,
    icon,
    path: base + path,
    alsoFor: alsoFor.map((p) => base + p),
    exact: path === '',
  });

  const overview = item('overview', $localize`:@@nav.overview:Overview`, 'home', '');
  const clanGames = item(
    'clan-games',
    $localize`:@@nav.clanGames:Clan Games`,
    'trophy',
    '/clan-games',
  );
  const donations = item('donations', $localize`:@@nav.donations:Donations`, 'gift', '/donations');
  const members = item('members', $localize`:@@nav.members:Members`, 'people', '/members');
  return {
    phone: [
      overview,
      clanGames,
      item('wars', $localize`:@@nav.war:War`, 'swords', '/wars', ['/war-league', '/raid-weekends']),
      donations,
      members,
    ],
    desktop: [
      overview,
      clanGames,
      item('wars', $localize`:@@nav.clanWar:Clan war`, 'swords', '/wars'),
      item('war-league', $localize`:@@nav.warLeague:Clan War League`, 'league', '/war-league'),
      item(
        'raid-weekends',
        $localize`:@@nav.raidWeekends:Raid Weekends`,
        'castle',
        '/raid-weekends',
      ),
      donations,
      members,
      ...(familyId === null
        ? []
        : [
            {
              id: 'family',
              label: $localize`:@@nav.family:Clan family`,
              icon: 'family' as const,
              path: '/families/' + encodeURIComponent(familyId),
              alsoFor: [],
              exact: false,
            },
          ]),
    ],
  };
}

/** Whether a navigation item is the current page for a router URL. */
export function isCurrent(item: NavItem, url: string): boolean {
  const path = withoutTrailingSlashes(url.split(/[?#]/)[0]);
  return [item.path, ...item.alsoFor].some(
    (candidate) => path === candidate || (!item.exact && path.startsWith(candidate + '/')),
  );
}
