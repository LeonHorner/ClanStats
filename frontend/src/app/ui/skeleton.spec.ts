import { TestBed } from '@angular/core/testing';
import { Skeleton } from './skeleton';

describe('Skeleton', () => {
  it('announces loading once and draws the requested lines', async () => {
    const fixture = TestBed.createComponent(Skeleton);
    fixture.componentRef.setInput('count', 5);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.getAttribute('role')).toBe('status');
    expect(element.textContent.trim()).toBe('Loading');
    expect(element.querySelectorAll('.line').length).toBe(5);
  });
});
