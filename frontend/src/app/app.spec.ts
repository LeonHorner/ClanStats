import { TestBed } from '@angular/core/testing';
import { Component } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';

@Component({ template: '<h1>Page</h1>' })
class Page {}

describe('App', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: '', component: Page },
          { path: 'clans/:clanTag', component: Page },
          { path: 'clans/:clanTag/:section', component: Page },
        ]),
      ],
    });
  });

  async function render(url: string): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(App);
    await TestBed.inject(Router).navigateByUrl(url);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const links = (element: HTMLElement, selector: string): string[] =>
    Array.from(element.querySelectorAll(selector)).map((link) => link.textContent.trim());

  it('shows no clan navigation outside clan pages', async () => {
    const element = await render('/');

    expect(element.querySelector('.tabbar')).toBeNull();
    expect(element.querySelector('.side-nav')).toBeNull();
  });

  it('shows the clan navigation on clan pages', async () => {
    const element = await render('/clans/2PQ0LY');

    expect(links(element, '.tab')).toEqual([
      'Overview',
      'Clan Games',
      'War',
      'Donations',
      'Members',
    ]);
    expect(links(element, '.side-link')).toContain('Clan War League');
  });

  it('marks the current page in both navigations', async () => {
    const element = await render('/clans/2PQ0LY/war-league');

    expect(links(element, '.tab[aria-current="page"]')).toEqual(['War']);
    expect(links(element, '.side-link[aria-current="page"]')).toEqual(['Clan War League']);
  });

  it('opens and closes the settings panel', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const button = element.querySelector<HTMLButtonElement>('[aria-controls="settings-panel"]');
    const panel = element.querySelector<HTMLElement>('#settings-panel');

    button?.click();
    await fixture.whenStable();
    expect(button?.getAttribute('aria-expanded')).toBe('true');
    expect(panel?.hidden).toBe(false);

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    await fixture.whenStable();
    expect(button?.getAttribute('aria-expanded')).toBe('false');
    expect(panel?.hidden).toBe(true);
  });

  it('links to the source code', async () => {
    const element = await render('/');

    const link = Array.from(element.querySelectorAll('a')).find(
      (a) => a.textContent.trim() === 'Source code',
    );
    expect(link?.getAttribute('href')).toBe('https://github.com/LeonHorner/ClanStats');
  });
});
