import { TestBed } from '@angular/core/testing';
import { TargetStatus } from '../api/api';
import { TargetStatusPill } from './target-status';

describe('TargetStatusPill', () => {
  async function render(status: TargetStatus): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(TargetStatusPill);
    fixture.componentRef.setInput('status', status);
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).querySelector('app-pill') as HTMLElement;
  }

  it.each([
    ['reached', 'reached', 'pill-ok'],
    ['in_progress', 'on the way', 'pill-warn'],
    ['missed', 'missed', 'pill-bad'],
  ] as const)('shows %s as "%s"', async (status, text, tone) => {
    const pill = await render(status);

    expect(pill.textContent.trim()).toBe(text);
    expect(pill.classList).toContain(tone);
  });
});
