import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Settings } from './settings';
import { SceneService } from '../core/scene.service';
import { ThemeService } from '../core/theme.service';

describe('Settings', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    document.documentElement.removeAttribute('data-scene');
  });

  async function render(): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(Settings);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('checks the current choices', async () => {
    const element = await render();

    const checked = Array.from(element.querySelectorAll<HTMLInputElement>('input:checked'));
    expect(checked.map((input) => [input.name, input.value])).toEqual([
      ['theme', 'system'],
      ['scene', 'clock'],
    ]);
  });

  it('applies the theme the visitor picks', async () => {
    const element = await render();

    element.querySelector<HTMLInputElement>('input[value="dark"]')?.click();

    expect(TestBed.inject(ThemeService).preference()).toBe('dark');
  });

  it('lets the scene follow the design and explains what that means', async () => {
    const element = await render();
    const hint = () => element.querySelector('#scene-hint')?.textContent.trim();
    expect(hint()).toBe('Day from 7 am to 7 pm, otherwise night.');

    element.querySelector<HTMLInputElement>('input[name="scene"][value="theme"]')?.click();
    await TestBed.inject(ApplicationRef).whenStable();

    expect(TestBed.inject(SceneService).preference()).toBe('theme');
    expect(hint()).toBe('Day in the light, night in the dark design.');
  });

  it('labels every option', async () => {
    const element = await render();

    const labels = Array.from(element.querySelectorAll('label')).map((l) => l.textContent.trim());
    expect(labels).toEqual(['Light', 'Dark', 'System', 'By time of day', 'Like the design']);
  });

  it('links to the page in each language and marks the current one', async () => {
    const element = await render();

    const links = Array.from(element.querySelectorAll('a'));
    expect(links.map((a) => a.getAttribute('href'))).toEqual(['/de/', '/en/']);
    expect(links.map((a) => a.getAttribute('lang'))).toEqual(['de', 'en']);
    expect(links.find((a) => a.getAttribute('aria-current') === 'true')?.textContent.trim()).toBe(
      'English',
    );
  });
});
