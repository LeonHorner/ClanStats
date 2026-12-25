import { TestBed } from '@angular/core/testing';
import { Component, TransferState } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { App } from './app';
import { ClanContext } from './core/clan-context';
import { RUNNING_VERSION_STATE } from './core/running-version';
import { SwUpdate, VersionEvent } from '@angular/service-worker';
import { Subject } from 'rxjs';

@Component({ template: '<h1>Page</h1>' })
class Page {}

describe('App', () => {
  let versionUpdates: Subject<VersionEvent>;

  beforeEach(() => {
    versionUpdates = new Subject<VersionEvent>();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: '', component: Page },
          { path: 'clans/:clanTag', component: Page },
          { path: 'clans/:clanTag/:section', component: Page },
          { path: 'players/:playerTag', component: Page },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: SwUpdate,
          useValue: { isEnabled: true, versionUpdates, unrecoverable: new Subject() },
        },
      ],
    });
  });

  /** Renders the shell at a URL; clan pages ask for the families, answered with `families`. */
  async function render(url: string, families: object[] = []): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(App);
    await TestBed.inject(Router).navigateByUrl(url);
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve, 0));
    for (const request of TestBed.inject(HttpTestingController).match('/api/v1/families')) {
      request.flush(families);
    }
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

  it('uses the top bar instead of the sidebar on the start page', async () => {
    const element = await render('/?from=link');

    expect(element.querySelector('.shell')?.classList).toContain('shell-start');
  });

  it('keeps the sidebar on other pages', async () => {
    const element = await render('/clans/2PQ0LY');

    expect(element.querySelector('.shell')?.classList).not.toContain('shell-start');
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

  it('shows the running version the server handed over', async () => {
    const url = 'https://example.test/releases/1.2.3';
    TestBed.inject(TransferState).set(RUNNING_VERSION_STATE, { name: '1.2.3', url });

    const element = await render('/');

    const link = element.querySelector(`.footer a[href="${url}"]`);
    expect(link?.textContent.trim()).toBe('Version 1.2.3');
  });

  it('shows no version when it is unknown', async () => {
    const element = await render('/');

    expect(element.querySelector('.footer')?.textContent).not.toContain('Version');
  });

  it("links the clan's family in the sidebar", async () => {
    const element = await render('/clans/2PQ0LY', [
      { id: 'other', name: 'Other Family', clans: [{ tag: '#9QGRJC' }] },
      { id: 'example', name: 'Example Family', clans: [{ tag: '#2PQ0LY' }] },
    ]);

    const family = element.querySelector('.side-link[href="/families/example"]');
    expect(family?.textContent.trim()).toBe('Clan family');
    expect(links(element, '.tab')).not.toContain('Clan family');
  });

  it("shows the navigation of a player's clan", async () => {
    TestBed.inject(ClanContext).clanTag.set('#2PQ0LY');

    const element = await render('/players/90LJQP');

    expect(element.querySelector('.tab')?.getAttribute('href')).toBe('/clans/2PQ0LY');
  });

  it('offers to reload when a new version is ready', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('.update-banner')).toBeNull();

    const version = { hash: 'b', appData: {} };
    versionUpdates.next({ type: 'VERSION_READY', currentVersion: version, latestVersion: version });
    await fixture.whenStable();

    expect(element.querySelector('.update-banner p')?.textContent).toBe(
      'A new version of ClanStats is ready.',
    );
    expect(element.querySelector('.update-banner button')?.textContent.trim()).toBe('Reload');
  });
});
