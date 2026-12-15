import { tagPath } from './clan-tag';

const segment = (tag: string): string => encodeURIComponent(tagPath(tag));

/** Path of a clan's resource in the ClanStats API, for example `/api/v1/clans/2PQ0LY/members`. */
export function clanApi(clanTag: string, path = ''): string {
  return `/api/v1/clans/${segment(clanTag)}${path}`;
}

/** Path of a player's resource in the ClanStats API. */
export function playerApi(playerTag: string, path = ''): string {
  return `/api/v1/players/${segment(playerTag)}${path}`;
}

/** Router path of a clan page, for example `/clans/2PQ0LY/clan-games`. */
export function clanLink(clanTag: string, path = ''): string {
  return `/clans/${tagPath(clanTag)}${path}`;
}

/** Router path of a player's page. */
export function playerLink(playerTag: string): string {
  return `/players/${tagPath(playerTag)}`;
}
