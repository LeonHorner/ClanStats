import { TestBed } from '@angular/core/testing';
import { Duration } from './duration';

describe('Duration', () => {
  async function render(seconds: number, minutes = false): Promise<string> {
    const fixture = TestBed.createComponent(Duration);
    fixture.componentRef.setInput('seconds', seconds);
    fixture.componentRef.setInput('minutes', minutes);
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).textContent.replace(/\s+/g, ' ').trim();
  }

  it('writes days and hours', async () => {
    expect(await render(86_400 + 20 * 3600 + 59 * 60)).toBe('1 day 20 h');
    expect(await render(3 * 86_400)).toBe('3 days 0 h');
  });

  it('writes hours below a day', async () => {
    expect(await render(6 * 3600 + 12 * 60)).toBe('6 h');
  });

  it('adds minutes below a day when asked', async () => {
    expect(await render(6 * 3600 + 12 * 60 + 30, true)).toBe('6 h 12 min');
    expect(await render(2 * 86_400 + 60, true)).toBe('2 days 0 h');
  });
});
