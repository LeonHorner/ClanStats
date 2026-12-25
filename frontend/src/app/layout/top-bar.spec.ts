import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ProductName, TopBar } from './top-bar';

@Component({
  imports: [ProductName],
  template: `@if (shown()) {
    <h1 appProductName>ClanStats</h1>
  }`,
})
class Page {
  readonly shown = signal(true);
}

describe('ProductName', () => {
  let report: (...isIntersecting: boolean[]) => void;

  beforeEach(() => {
    vi.stubGlobal(
      'IntersectionObserver',
      class {
        constructor(callback: (entries: Partial<IntersectionObserverEntry>[]) => void) {
          report = (...values) => {
            callback(values.map((isIntersecting) => ({ isIntersecting })));
          };
        }
        readonly observe = vi.fn();
        readonly disconnect = vi.fn();
      },
    );
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('tells the top bar when the name leaves and when it is back', async () => {
    await TestBed.createComponent(Page).whenStable();
    const topBar = TestBed.inject(TopBar);

    report(false);
    expect(topBar.nameGone()).toBe(true);

    report(false, true);
    expect(topBar.nameGone()).toBe(false);
  });

  it('leaves nothing behind for the next page', async () => {
    const fixture = TestBed.createComponent(Page);
    await fixture.whenStable();
    report(false);

    fixture.componentInstance.shown.set(false);
    await fixture.whenStable();

    expect(TestBed.inject(TopBar).nameGone()).toBe(false);
  });
});
