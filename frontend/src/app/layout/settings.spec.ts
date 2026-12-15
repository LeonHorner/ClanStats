import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Settings } from './settings';
import { ThemeService } from '../core/theme.service';

describe('Settings', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  async function render(): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(Settings);
    fixture.componentRef.setInput('idPrefix', 'test');
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('checks the current theme choice', async () => {
    const element = await render();

    const checked = element.querySelector<HTMLInputElement>('input:checked');
    expect(checked?.value).toBe('system');
  });

  it('applies the theme the visitor picks', async () => {
    const element = await render();

    element.querySelector<HTMLInputElement>('input[value="dark"]')?.click();

    expect(TestBed.inject(ThemeService).preference()).toBe('dark');
  });

  it('labels every theme option', async () => {
    const element = await render();

    const labels = Array.from(element.querySelectorAll('label')).map((l) => l.textContent.trim());
    expect(labels).toEqual(['Light', 'Dark', 'System']);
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
