import { TestBed } from '@angular/core/testing';
import { LateJoinHint } from './late-join-hint';

describe('LateJoinHint', () => {
  it('names the day of joining and the time left then', async () => {
    const fixture = TestBed.createComponent(LateJoinHint);
    fixture.componentRef.setInput('lateJoin', {
      day: 3,
      joinedAt: '2026-12-24T12:00:00Z',
      remainingSeconds: 3 * 86_400 + 20 * 3600,
    });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent.replace(/\s+/g, ' ').trim()).toBe(
      'Joined on day 3 · 3 days 20 h left then',
    );
  });
});
