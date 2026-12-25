import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { TopBar } from '../../layout/top-bar';
import { SkyColor } from './sky-color';

@Component({
  imports: [SkyColor],
  template: `@if (shown()) {
    <h1 appSkyColor>ClanStats</h1>
  }`,
})
class Page {
  readonly shown = signal(true);
}

describe('SkyColor', () => {
  const root = document.documentElement;
  const color = () => document.querySelector<HTMLMetaElement>('meta[name="theme-color"]')?.content;

  beforeEach(() => {
    root.style.setProperty('--scene-sky', '#62b0e1');
  });

  afterEach(() => {
    root.removeAttribute('style');
    root.removeAttribute('data-scene');
  });

  it('colors the status bar like the sky until the top bar covers it', async () => {
    const fixture = TestBed.createComponent(Page);
    await fixture.whenStable();
    expect(color()).toBe('#62b0e1');

    TestBed.inject(TopBar).nameGone.set(true);
    await fixture.whenStable();
    expect(color()).toBeUndefined();

    TestBed.inject(TopBar).nameGone.set(false);
    await fixture.whenStable();
    expect(color()).toBe('#62b0e1');
  });

  it('follows the scene from day to night', async () => {
    const fixture = TestBed.createComponent(Page);
    await fixture.whenStable();

    root.style.setProperty('--scene-sky', '#0c1427');
    root.setAttribute('data-scene', 'night');

    await vi.waitFor(() => {
      expect(color()).toBe('#0c1427');
    });
  });

  it('leaves nothing behind for the next page', async () => {
    const fixture = TestBed.createComponent(Page);
    await fixture.whenStable();

    fixture.componentInstance.shown.set(false);
    await fixture.whenStable();

    expect(color()).toBeUndefined();
  });
});
