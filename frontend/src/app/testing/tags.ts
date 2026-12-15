const TAG_CHARACTERS = '0289PYLQGRJCUV';

/**
 * An invented tag for a name in a test, made only of the characters real tags use, so fixtures
 * never look like real players or clans.
 */
export function testTag(name: string): string {
  return (
    '#' + Array.from(name.toUpperCase(), (char) => TAG_CHARACTERS[char.charCodeAt(0) % 14]).join('')
  );
}
