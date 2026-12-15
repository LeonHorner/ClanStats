import { DOCUMENT } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { PageMeta } from './page-meta';

describe('PageMeta', () => {
  function setUp() {
    TestBed.configureTestingModule({});
    const document = TestBed.inject(DOCUMENT);
    for (const node of Array.from(document.head.querySelectorAll('meta, link[rel="alternate"]'))) {
      node.remove();
    }
    return { meta: TestBed.inject(PageMeta), document };
  }

  const content = (document: Document, selector: string) =>
    document.head.querySelector(selector)?.getAttribute('content');

  it('writes the title, description and link preview', () => {
    const { meta, document } = setUp();

    meta.set({
      title: 'Clan Games · Example Clan · ClanStats',
      description: 'Points of every member',
    });

    expect(TestBed.inject(Title).getTitle()).toBe('Clan Games · Example Clan · ClanStats');
    expect(content(document, 'meta[name="description"]')).toBe('Points of every member');
    expect(content(document, 'meta[property="og:title"]')).toBe(
      'Clan Games · Example Clan · ClanStats',
    );
    expect(content(document, 'meta[property="og:description"]')).toBe('Points of every member');
    expect(content(document, 'meta[property="og:url"]')).toBe(document.location.href);
    expect(content(document, 'meta[property="og:image"]')).toMatch(/\/icons\/icon-512\.png$/);
    expect(content(document, 'meta[name="twitter:card"]')).toBe('summary');
  });

  it('replaces the tags of the previous page', () => {
    const { meta, document } = setUp();

    meta.set({ title: 'First', description: 'one' });
    meta.set({ title: 'Second', description: 'two' });

    expect(document.head.querySelectorAll('meta[name="description"]').length).toBe(1);
    expect(content(document, 'meta[name="description"]')).toBe('two');
    expect(document.head.querySelectorAll('link[rel="alternate"]').length).toBe(2);
  });

  it('links the page in every language', () => {
    const { meta, document } = setUp();

    meta.set({ title: 'Page', description: 'text' });

    const links = Array.from(document.head.querySelectorAll('link[rel="alternate"]'));
    expect(links.map((link) => link.getAttribute('hreflang'))).toEqual(['de', 'en']);
    expect(links.map((link) => new URL(link.getAttribute('href') ?? '').pathname)).toEqual([
      '/de' + document.location.pathname.replace(/\/$/, '/'),
      '/en' + document.location.pathname.replace(/\/$/, '/'),
    ]);
  });
});
