import { LANGUAGE_CODES } from './languages';

/** The legal documents an installation publishes. */
export const LEGAL_DOCUMENTS = ['imprint', 'privacy', 'terms'] as const;
export type LegalDocumentName = (typeof LEGAL_DOCUMENTS)[number];

export function isLegalDocument(name: string): name is LegalDocumentName {
  return (LEGAL_DOCUMENTS as readonly string[]).includes(name);
}

/** The language of the legal documents for a locale such as `de` or `en-US`; null if unknown. */
export function legalLanguage(locale: string): string | null {
  const language = locale.split('-')[0];
  return LANGUAGE_CODES.includes(language) ? language : null;
}

/** Files that may hold a document, in order of preference. */
export function legalFileNames(name: LegalDocumentName, language: string | null): string[] {
  const common = name + '.html';
  return language === null ? [common] : [name + '.' + language + '.html', common];
}
