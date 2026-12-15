import { TestBed } from '@angular/core/testing';
import { Component } from '@angular/core';
import { Pill } from './pill';

@Component({
  imports: [Pill],
  template: `<app-pill tone="bad">missed</app-pill>`,
})
class Host {}

describe('Pill', () => {
  it('shows its text with the tone as a class', async () => {
    const fixture = TestBed.createComponent(Host);
    await fixture.whenStable();

    const pill = (fixture.nativeElement as HTMLElement).querySelector('app-pill');
    expect(pill?.textContent).toBe('missed');
    expect(pill?.classList).toContain('pill-bad');
  });
});
