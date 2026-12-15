import { languageLinks } from './languages';

describe('languageLinks', () => {
  it('links every language to the same page under its prefix', () => {
    expect(languageLinks('de', '/clans/2PQ0LY/members?sort=name')).toEqual([
      { code: 'de', name: 'Deutsch', href: '/de/clans/2PQ0LY/members?sort=name', current: true },
      { code: 'en', name: 'English', href: '/en/clans/2PQ0LY/members?sort=name', current: false },
    ]);
  });

  it('links the start page', () => {
    expect(languageLinks('en', '/').map((link) => link.href)).toEqual(['/de/', '/en/']);
  });

  it('marks the language of a regional locale as current', () => {
    expect(languageLinks('en-US', '/').find((link) => link.current)?.code).toBe('en');
  });

  it('accepts a URL without a leading slash', () => {
    expect(languageLinks('en', 'clans')[0].href).toBe('/de/clans');
  });
});
