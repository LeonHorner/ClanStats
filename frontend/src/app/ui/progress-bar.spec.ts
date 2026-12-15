import { TestBed } from '@angular/core/testing';
import { ProgressBar } from './progress-bar';

describe('ProgressBar', () => {
  async function render(value: number, max: number): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(ProgressBar);
    fixture.componentRef.setInput('value', value);
    fixture.componentRef.setInput('max', max);
    fixture.componentRef.setInput('label', 'Progress to the target');
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const width = (element: HTMLElement): string =>
    element.querySelector<HTMLElement>('.fill')?.style.width ?? '';

  it('exposes value, range and label to assistive technology', async () => {
    const element = await render(550, 1000);

    expect(element.getAttribute('role')).toBe('progressbar');
    expect(element.getAttribute('aria-valuenow')).toBe('550');
    expect(element.getAttribute('aria-valuemin')).toBe('0');
    expect(element.getAttribute('aria-valuemax')).toBe('1000');
    expect(element.getAttribute('aria-label')).toBe('Progress to the target');
  });

  it('fills in proportion to the value', async () => {
    expect(width(await render(550, 1000))).toBe('55%');
  });

  it('stops at full when the value passes the maximum', async () => {
    expect(width(await render(4000, 1000))).toBe('100%');
  });

  it('stays empty for a negative value or without a maximum', async () => {
    expect(width(await render(-5, 1000))).toBe('0%');
    expect(width(await render(10, 0))).toBe('0%');
  });
});
