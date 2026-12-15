/**
 * Player and clan tags start with `#` in the game. URLs carry them without the `#`, upper case.
 */
export function tagPath(tag: string): string {
  return tag.replace(/^#/, '').toUpperCase();
}

/** The game tag for a tag taken from a URL. */
export function tagFromPath(path: string): string {
  return '#' + tagPath(path);
}
