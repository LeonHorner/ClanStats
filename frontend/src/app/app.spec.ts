import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ApplicationRef, Component, TransferState } from '@angular/core';
import { Location } from '@angular/common';
import { provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { App } from './app';
import { ClanContext } from './core/clan-context';
import { CLOCK } from './core/clock';
import { LANGUAGE_SWITCH_KEY } from './core/language-switch';
import { TopBar } from './layout/top-bar';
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

  afterEach(() => {
    document.documentElement.removeAttribute('data-scene');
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

  it('uses the frame of the opened page before the router has loaded it', () => {
    TestBed.inject(Location).go('/clans/2PQ0LY');

    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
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

  describe('settings', () => {
    let element: HTMLElement;
    let button: HTMLButtonElement;
    let panel: HTMLElement;
    let stable: () => Promise<unknown>;

    beforeEach(async () => {
      const fixture = TestBed.createComponent(App);
      element = fixture.nativeElement as HTMLElement;
      // Focus and document-wide clicks need an element in the document.
      document.body.append(element);
      stable = () => fixture.whenStable();
      await stable();
      button = element.querySelector<HTMLButtonElement>('.topbar [aria-controls]') ?? never();
      panel = element.querySelector<HTMLElement>('#settings-panel') ?? never();
      button.click();
      await stable();
    });

    const never = (): never => {
      throw new Error('not rendered');
    };

    it('open at the button', () => {
      expect(button.getAttribute('aria-expanded')).toBe('true');
      expect(panel.hidden).toBe(false);
    });

    it('close with Escape and return the focus to the button', async () => {
      panel.querySelector<HTMLInputElement>('input')?.focus();

      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      await stable();

      expect(button.getAttribute('aria-expanded')).toBe('false');
      expect(panel.hidden).toBe(true);
      expect(document.activeElement).toBe(button);
    });

    it('close with a click next to them, not with one inside', async () => {
      panel.querySelector<HTMLElement>('legend')?.click();
      await stable();
      expect(panel.hidden).toBe(false);

      element.querySelector<HTMLElement>('main')?.click();
      await stable();
      expect(panel.hidden).toBe(true);
    });

    it('close when the keyboard moves on to the page', async () => {
      const move = (to: Element | null) =>
        panel.dispatchEvent(new FocusEvent('focusout', { bubbles: true, relatedTarget: to }));
      move(panel.querySelector('a'));
      await stable();
      expect(panel.hidden).toBe(false);

      move(element.querySelector('.footer a'));
      await stable();
      expect(panel.hidden).toBe(true);
    });

    it('stay open while the page still starts, and close on the way to another page', async () => {
      await TestBed.inject(Router).navigateByUrl('/players/90LJQP');
      await stable();
      expect(panel.hidden).toBe(false);

      await TestBed.inject(Router).navigateByUrl('/');
      await stable();
      expect(panel.hidden).toBe(true);
    });
  });

  describe('after a switch of the language', () => {
    const root = document.documentElement;
    let fixture: ComponentFixture<App>;
    let element: HTMLElement;
    let styles: HTMLStyleElement;

    // Like index.html, which shows the panel before the application starts.
    beforeEach(() => {
      styles = document.createElement('style');
      styles.textContent = '[data-settings] .settings-panel[hidden] { display: flex; }';
      document.head.append(styles);
    });

    async function open(keyboard: boolean): Promise<HTMLElement | null> {
      const url = location.pathname + location.search;
      sessionStorage.setItem(LANGUAGE_SWITCH_KEY, JSON.stringify({ url, scroll: 300, keyboard }));
      root.setAttribute('data-settings', '');
      fixture = TestBed.createComponent(App);
      element = fixture.nativeElement as HTMLElement;
      document.body.append(element);
      await fixture.whenStable();
      return element.querySelector<HTMLElement>('#settings-panel');
    }

    afterEach(() => {
      styles.remove();
      sessionStorage.clear();
      root.removeAttribute('data-settings');
    });

    it('keeps the settings open', async () => {
      const panel = await open(false);

      expect(panel?.hidden).toBe(false);
      expect(panel?.contains(document.activeElement)).toBe(false);
    });

    it('keeps the focus of the keyboard on the language', async () => {
      await open(true);

      expect(document.activeElement?.textContent.trim()).toBe('English');
    });

    it('closes the settings as usual', async () => {
      const panel = await open(false);

      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      await fixture.whenStable();

      expect(panel?.hidden).toBe(true);
      expect(root.hasAttribute('data-settings')).toBe(false);
    });
  });

  it('shows the name in the top bar of the start page once the page no longer does', async () => {
    const element = await render('/');
    const topbar = element.querySelector('.topbar');
    expect(topbar?.classList).toContain('topbar-clear');

    TestBed.inject(TopBar).nameGone.set(true);
    await TestBed.inject(ApplicationRef).whenStable();

    expect(topbar?.classList).not.toContain('topbar-clear');
  });

  it('always shows the name in the top bar of other pages', async () => {
    const element = await render('/clans/2PQ0LY');

    expect(element.querySelector('.topbar')?.classList).not.toContain('topbar-clear');
  });

  it('shows the scene of the time when the visitor returns to the open page', async () => {
    let hour = 12;
    TestBed.overrideProvider(CLOCK, { useValue: () => new Date(2026, 0, 15, hour) });
    await render('/');
    expect(document.documentElement.getAttribute('data-scene')).toBe('day');

    hour = 20;
    document.dispatchEvent(new Event('visibilitychange'));

    expect(document.documentElement.getAttribute('data-scene')).toBe('night');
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
