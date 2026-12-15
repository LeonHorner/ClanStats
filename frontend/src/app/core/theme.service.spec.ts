import { TestBed } from '@angular/core/testing';
import { PLATFORM_ID } from '@angular/core';
import { THEME_STORAGE_KEY, ThemeService } from './theme.service';

describe('ThemeService', () => {
  let root: HTMLElement;

  beforeEach(() => {
    localStorage.clear();
    root = document.documentElement;
    root.removeAttribute('data-theme');
  });

  afterEach(() => {
    localStorage.clear();
    root.removeAttribute('data-theme');
  });

  it('follows the system when nothing was chosen', () => {
    expect(TestBed.inject(ThemeService).preference()).toBe('system');
  });

  it('starts with the stored choice', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'dark');
    expect(TestBed.inject(ThemeService).preference()).toBe('dark');
  });

  it('ignores an unknown stored value', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'purple');
    expect(TestBed.inject(ThemeService).preference()).toBe('system');
  });

  it('applies and stores a light or dark choice', () => {
    const theme = TestBed.inject(ThemeService);

    theme.choose('dark');

    expect(theme.preference()).toBe('dark');
    expect(root.getAttribute('data-theme')).toBe('dark');
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
  });

  it('forgets the choice when going back to the system setting', () => {
    const theme = TestBed.inject(ThemeService);
    theme.choose('light');

    theme.choose('system');

    expect(theme.preference()).toBe('system');
    expect(root.hasAttribute('data-theme')).toBe(false);
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBeNull();
  });

  it('neither reads nor writes storage on the server', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'dark');
    TestBed.configureTestingModule({ providers: [{ provide: PLATFORM_ID, useValue: 'server' }] });
    const theme = TestBed.inject(ThemeService);

    theme.choose('light');

    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
  });
});
