import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PeriodSwitcher } from './period-switcher';

describe('PeriodSwitcher', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  async function render(previous: string | null, next: string | null): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(PeriodSwitcher);
    fixture.componentRef.setInput('label', 'December 2026');
    fixture.componentRef.setInput('detail', 'Day 4 of 6');
    fixture.componentRef.setInput('previous', previous);
    fixture.componentRef.setInput('next', next);
    fixture.componentRef.setInput('previousLabel', 'Earlier Clan Games');
    fixture.componentRef.setInput('nextLabel', 'Later Clan Games');
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the period as a heading with its state', async () => {
    const element = await render(null, null);

    expect(element.querySelector('h2')?.textContent).toBe('December 2026');
    expect(element.querySelector('.meta')?.textContent).toBe('Day 4 of 6');
  });

  it('links to the neighboring periods with accessible names', async () => {
    const element = await render('/clans/X/clan-games/1', '/clans/X/clan-games/3');

    const links = Array.from(element.querySelectorAll('a'));
    expect(links.map((a) => a.getAttribute('href'))).toEqual([
      '/clans/X/clan-games/1',
      '/clans/X/clan-games/3',
    ]);
    expect(links.map((a) => a.getAttribute('aria-label'))).toEqual([
      'Earlier Clan Games',
      'Later Clan Games',
    ]);
  });

  it('shows disabled arrows at the ends', async () => {
    const element = await render(null, '/clans/X/clan-games/3');

    expect(element.querySelectorAll('a').length).toBe(1);
    expect(element.querySelectorAll('[aria-disabled="true"]').length).toBe(1);
  });
});
