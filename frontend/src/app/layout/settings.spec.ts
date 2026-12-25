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

  async function render(startPage = true): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(Settings);
    fixture.componentRef.setInput('startPage', startPage);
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

  it('lets the scene follow the design', async () => {
    const element = await render();

    element.querySelector<HTMLInputElement>('input[name="scene"][value="theme"]')?.click();
    await TestBed.inject(ApplicationRef).whenStable();

    expect(TestBed.inject(SceneService).preference()).toBe('theme');
  });

  it('offers the scene on the start page only', async () => {
    const element = await render(false);

    const names = Array.from(element.querySelectorAll('input')).map((input) => input.name);
    expect(names).toEqual(['theme', 'theme', 'theme']);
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
