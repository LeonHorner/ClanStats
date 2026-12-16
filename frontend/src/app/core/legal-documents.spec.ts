import { isLegalDocument, legalFileNames, legalLanguage } from './legal-documents';

describe('legalLanguage', () => {
  it('is the language of a regional locale', () => {
    expect(legalLanguage('en-US')).toBe('en');
  });

  it('is the locale itself without a region', () => {
    expect(legalLanguage('de')).toBe('de');
  });

  it('is unknown for a language without an interface', () => {
    expect(legalLanguage('fr')).toBeNull();
  });
});

describe('legalFileNames', () => {
  it('prefers the document in the language, then the one for all languages', () => {
    expect(legalFileNames('privacy', 'de')).toEqual(['privacy.de.html', 'privacy.html']);
  });

  it('without a language is the document for all languages', () => {
    expect(legalFileNames('imprint', null)).toEqual(['imprint.html']);
  });
});

describe('isLegalDocument', () => {
  it('knows the documents an installation publishes', () => {
    expect(['imprint', 'privacy', 'terms'].every(isLegalDocument)).toBe(true);
  });

  it('knows no other documents', () => {
    expect(isLegalDocument('cookies')).toBe(false);
  });
});
