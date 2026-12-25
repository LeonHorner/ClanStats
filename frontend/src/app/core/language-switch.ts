import { DOCUMENT, Injectable, inject, isDevMode } from '@angular/core';

/** Storage key, also read by the inline scripts in index.html before the first paint. */
export const LANGUAGE_SWITCH_KEY = 'clanstats-language-switch';

/** What the visitor saw when switching the language. */
export interface KeptView {
  /** Path and query of the page in the other language. */
  readonly url: string;
  /** How far the page was scrolled, in pixels. */
  readonly scroll: number;
  /** Whether the keyboard was used, so that the focus has to stay visible. */
  readonly keyboard: boolean;
}

/**
 * Carries the view over to the page in the other language, which is a new document: the settings
 * stay open and the page stays where it was. Session storage limits it to this tab.
 */
@Injectable({ providedIn: 'root' })
export class LanguageSwitch {
  private readonly document = inject(DOCUMENT);

  /** Remembers the view for the page that a language link opens. */
  remember(link: HTMLAnchorElement): void {
    const view: KeptView = {
      url: link.pathname + link.search,
      scroll: Math.round(this.document.defaultView?.scrollY ?? 0),
      keyboard: link.matches(':focus-visible'),
    };
    try {
      sessionStorage.setItem(LANGUAGE_SWITCH_KEY, JSON.stringify(view));
    } catch (error: unknown) {
      // Storage can be disabled; the other page then opens at its top with closed settings.
      if (isDevMode()) {
        console.warn('View not kept', error);
      }
    }
  }

  /** The view to continue on this page, once; null unless a language link opened the page. */
  take(): KeptView | null {
    try {
      const view = JSON.parse(
        sessionStorage.getItem(LANGUAGE_SWITCH_KEY) ?? 'null',
      ) as KeptView | null;
      sessionStorage.removeItem(LANGUAGE_SWITCH_KEY);
      const { pathname, search } = this.document.location;
      // A link opened in a new tab leaves a view behind that belongs to no page of this tab.
      return view?.url === pathname + search ? view : null;
    } catch {
      return null;
    }
  }
}
