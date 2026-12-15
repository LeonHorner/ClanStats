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

/** Whether a text is a game tag: the characters tags are made of, with or without `#`. */
export function isTag(text: string): boolean {
  return /^#?[0289PYLQGRJCUV]+$/i.test(text);
}
