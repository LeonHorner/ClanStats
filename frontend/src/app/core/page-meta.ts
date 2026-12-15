import { PlatformLocation } from '@angular/common';
import { DOCUMENT, Injectable, LOCALE_ID, inject, signal } from '@angular/core';
import { Meta, Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';
import { languageLinks } from './languages';

/** Title and description of a page, for the browser tab, search engines and link previews. */
export interface PageDescription {
  /** The whole title, for example "Clan Games · Example Clan · ClanStats". */
  readonly title: string;
  readonly description: string;
}

export const DEFAULT_DESCRIPTION = $localize`:@@meta.description:Clan Games, wars and donations of Clash of Clans clans, with the history of every member.`;

/**
 * Writes the metadata of the current page: title, description, Open Graph tags for link previews
 * and links to the page in the other languages. Pages rendered on the server carry it in their
 * HTML.
 */
@Injectable({ providedIn: 'root' })
export class PageMeta {
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);
  private readonly document = inject(DOCUMENT);
  private readonly locale = inject(LOCALE_ID);
  private readonly platformLocation = inject(PlatformLocation);
  private readonly navigations = signal(0);

  /**
   * Changes after every navigation, when the route's title was written. Pages that describe
   * themselves with loaded data read it in their effect, so they write their description again.
   */
  readonly navigation = this.navigations.asReadonly();

  /** Writes the description of a route; pages with data overwrite it. */
  setRoute(page: PageDescription): void {
    this.set(page);
    this.navigations.update((count) => count + 1);
  }

  set(page: PageDescription): void {
    const url = this.document.location.href;
    this.title.setTitle(page.title);
    const tags: [string, string, string][] = [
      ['name', 'description', page.description],
      ['property', 'og:title', page.title],
      ['property', 'og:description', page.description],
      ['property', 'og:type', 'website'],
      ['property', 'og:site_name', 'ClanStats'],
      ['property', 'og:locale', this.locale.startsWith('de') ? 'de_DE' : 'en_US'],
      ['property', 'og:url', url],
      ['property', 'og:image', this.assetUrl('icons/icon-512.png')],
      ['name', 'twitter:card', 'summary'],
    ];
    for (const [attribute, name, content] of tags) {
      this.meta.updateTag({ [attribute]: name, content }, `${attribute}="${name}"`);
    }
    this.alternates(url);
  }

  /** Absolute URL of a file of the build, under the language's base path. */
  private assetUrl(path: string): string {
    const base = this.platformLocation.getBaseHrefFromDOM();
    return new URL(base + path, this.document.location.origin).href;
  }

  /** `<link rel="alternate" hreflang>` to the same page in every language. */
  private alternates(url: string): void {
    const location = new URL(url);
    const path = location.pathname.replace(/^\/(de|en)(?=\/|$)/, '') + location.search;
    const head = this.document.head;
    for (const link of Array.from(head.querySelectorAll('link[rel="alternate"][hreflang]'))) {
      link.remove();
    }
    for (const language of languageLinks(this.locale, path)) {
      const link = this.document.createElement('link');
      link.setAttribute('rel', 'alternate');
      link.setAttribute('hreflang', language.code);
      link.setAttribute('href', location.origin + language.href);
      head.appendChild(link);
    }
  }
}

/** Gives every route the title from its route configuration and the default description. */
@Injectable()
export class PageTitleStrategy extends TitleStrategy {
  private readonly pageMeta = inject(PageMeta);

  override updateTitle(snapshot: RouterStateSnapshot): void {
    this.pageMeta.setRoute({
      title: this.buildTitle(snapshot) ?? 'ClanStats',
      description: DEFAULT_DESCRIPTION,
    });
  }
}
