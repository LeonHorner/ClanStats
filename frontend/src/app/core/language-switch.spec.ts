import { TestBed } from '@angular/core/testing';
import { LANGUAGE_SWITCH_KEY, LanguageSwitch } from './language-switch';

describe('LanguageSwitch', () => {
  const linkTo = (href: string): HTMLAnchorElement => {
    const link = document.createElement('a');
    link.href = href;
    return link;
  };

  beforeEach(() => {
    sessionStorage.clear();
  });

  afterEach(() => {
    sessionStorage.clear();
    vi.restoreAllMocks();
  });

  it('hands the view over to the page the link opens, once', () => {
    vi.spyOn(window, 'scrollY', 'get').mockReturnValue(120.4);
    const languageSwitch = TestBed.inject(LanguageSwitch);

    languageSwitch.remember(linkTo(location.pathname + location.search));

    expect(languageSwitch.take()).toEqual({
      url: location.pathname + location.search,
      scroll: 120,
      keyboard: false,
    });
    expect(languageSwitch.take()).toBeNull();
  });

  it.each(['/en/other', '?sort=name'])('drops the view of another page: %s', (href) => {
    const languageSwitch = TestBed.inject(LanguageSwitch);

    languageSwitch.remember(linkTo(href));

    expect(languageSwitch.take()).toBeNull();
    expect(sessionStorage.getItem(LANGUAGE_SWITCH_KEY)).toBeNull();
  });

  it('starts normally without a kept view', () => {
    expect(TestBed.inject(LanguageSwitch).take()).toBeNull();
  });

  it('starts normally with an unreadable view', () => {
    sessionStorage.setItem(LANGUAGE_SWITCH_KEY, '{');

    expect(TestBed.inject(LanguageSwitch).take()).toBeNull();
  });
});
