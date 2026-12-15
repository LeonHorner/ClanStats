import { TestBed } from '@angular/core/testing';
import { ErrorState } from './error-state';

describe('ErrorState', () => {
  it('announces the problem and offers to try again', async () => {
    const fixture = TestBed.createComponent(ErrorState);
    let retried = 0;
    fixture.componentInstance.retry.subscribe(() => retried++);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    element.querySelector('button')?.click();

    expect(element.getAttribute('role')).toBe('alert');
    expect(element.textContent).toContain('The data could not be loaded.');
    expect(retried).toBe(1);
  });
});
