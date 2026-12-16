/** A language the interface is available in, as a link to the same page in that language. */
export interface LanguageLink {
  readonly code: string;
  /** The language's own name, so that visitors find their language whatever is shown now. */
  readonly name: string;
  readonly href: string;
  readonly current: boolean;
}

const LANGUAGES = [
  { code: 'de', name: 'Deutsch' },
  { code: 'en', name: 'English' },
] as const;

/** Codes of the languages the interface is available in. */
export const LANGUAGE_CODES: readonly string[] = LANGUAGES.map(({ code }) => code);

/**
 * Links to the current page in every language. Each language is a separate build served under its
 * own path prefix, so switching loads the page again under the other prefix.
 *
 * @param locale the locale of the running build, for example `de` or `en-US`
 * @param url the router URL of the current page, without the language prefix
 */
export function languageLinks(locale: string, url: string): LanguageLink[] {
  const current = locale.split('-')[0];
  const path = url.startsWith('/') ? url : '/' + url;
  return LANGUAGES.map(({ code, name }) => ({
    code,
    name,
    href: '/' + code + path,
    current: code === current,
  }));
}
