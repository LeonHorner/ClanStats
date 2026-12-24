import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Provider } from '@angular/core';
import { TitleStrategy, provideRouter, withComponentInputBinding } from '@angular/router';
import { PageTitleStrategy } from '../core/page-meta';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { CLOCK } from '../core/clock';

/** Test fixtures use invented clans and players; tags only use characters of real tags. */
export const CLAN_TAG = '#2PQ0LY';

/**
 * Renders a page of the application at a URL with a fixed time and a fake HTTP backend. Requests
 * are answered with {@link PageHarness.respond}.
 */
export class PageHarness {
  private constructor(
    readonly router: RouterTestingHarness,
    readonly http: HttpTestingController,
  ) {}

  static async open(url: string, now: string, providers: Provider[] = []): Promise<PageHarness> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        { provide: TitleStrategy, useClass: PageTitleStrategy },
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: CLOCK, useValue: () => new Date(now) },
        ...providers,
      ],
    });
    const router = await RouterTestingHarness.create(url);
    const harness = new PageHarness(router, TestBed.inject(HttpTestingController));
    await harness.settle();
    return harness;
  }

  get element(): HTMLElement {
    const element = this.router.routeNativeElement;
    if (!element) {
      throw new Error('The URL shows no page');
    }
    return element;
  }

  /** The first element matching a selector; fails the test if there is none. */
  find(selector: string): HTMLElement {
    const element = this.element.querySelector(selector);
    if (!(element instanceof HTMLElement)) {
      throw new Error('Nothing matches ' + selector);
    }
    return element;
  }

  /** The first input field matching a selector; fails the test if there is none. */
  input(selector: string): HTMLInputElement {
    const element = this.find(selector);
    if (!(element instanceof HTMLInputElement)) {
      throw new Error(selector + ' is no input field');
    }
    return element;
  }

  /** Answers the open request for a URL (path and query) and renders the result. */
  async respond(url: string, body: object | null): Promise<void> {
    this.http.expectOne(url).flush(body);
    await this.settle();
  }

  /** Fails the open request for a URL with an HTTP status. */
  async fail(url: string, status: number): Promise<void> {
    this.http.expectOne(url).flush(null, { status, statusText: 'Error' });
    await this.settle();
  }

  /** Answers every open request whose URL is in the table and renders the result. */
  async respondAll(responses: Record<string, object | null>): Promise<void> {
    for (const [url, body] of Object.entries(responses)) {
      this.http.expectOne(url).flush(body);
    }
    await this.settle();
  }

  /**
   * Renders the answered data. Waiting for stability would wait for the requests that the answer
   * starts, so the harness renders a few times instead.
   */
  async settle(): Promise<void> {
    for (let i = 0; i < 3; i++) {
      await new Promise((resolve) => setTimeout(resolve, 0));
      this.router.fixture.detectChanges();
    }
  }

  /** Text of the elements matching a selector, with collapsed white space. */
  texts(selector: string): string[] {
    return Array.from(this.element.querySelectorAll(selector)).map((node) =>
      node.textContent.replace(/\s+/g, ' ').trim(),
    );
  }

  text(selector: string): string {
    return this.texts(selector)[0] ?? '';
  }

  /** Verifies that no request is left unanswered. */
  verify(): void {
    this.http.verify();
  }
}

export const clanResponse = {
  tag: CLAN_TAG,
  name: 'Example Clan',
  memberCount: 42,
  tracked: true,
  formerlyTracked: false,
  updatedAt: '2026-12-25T10:00:00Z',
  badgeUrl: null,
};
