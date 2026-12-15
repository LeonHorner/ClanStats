import { DOCUMENT, Injectable, PLATFORM_ID, inject, isDevMode, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';

/** The theme a visitor picked: follow the system setting, or always light or dark. */
export type ThemePreference = 'system' | 'light' | 'dark';

/** Storage key, also read by the inline script in index.html before the first paint. */
export const THEME_STORAGE_KEY = 'clanstats-theme';

/**
 * Keeps the visitor's theme choice. "system" leaves the choice to `prefers-color-scheme`; light and
 * dark set `data-theme` on the root element and are remembered in local storage.
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly document = inject(DOCUMENT);
  private readonly browser = isPlatformBrowser(inject(PLATFORM_ID));
  private readonly current = signal<ThemePreference>(this.stored());

  /** The current choice. */
  readonly preference = this.current.asReadonly();

  /** Applies and remembers a choice. */
  choose(preference: ThemePreference): void {
    this.current.set(preference);
    const root = this.document.documentElement;
    if (preference === 'system') {
      root.removeAttribute('data-theme');
    } else {
      root.setAttribute('data-theme', preference);
    }
    this.store(preference);
  }

  private stored(): ThemePreference {
    if (!this.browser) {
      return 'system';
    }
    try {
      const value = localStorage.getItem(THEME_STORAGE_KEY);
      return value === 'light' || value === 'dark' ? value : 'system';
    } catch {
      return 'system';
    }
  }

  private store(preference: ThemePreference): void {
    if (!this.browser) {
      return;
    }
    try {
      if (preference === 'system') {
        localStorage.removeItem(THEME_STORAGE_KEY);
      } else {
        localStorage.setItem(THEME_STORAGE_KEY, preference);
      }
    } catch (error: unknown) {
      // Storage can be disabled; the choice then lasts for this visit only.
      if (isDevMode()) {
        console.warn('Theme choice not stored', error);
      }
    }
  }
}
