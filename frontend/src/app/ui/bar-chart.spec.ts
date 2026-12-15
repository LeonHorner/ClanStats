import { TestBed } from '@angular/core/testing';
import { BarChart, Bar } from './bar-chart';

describe('BarChart', () => {
  const days: Bar[] = [
    { label: 'Day 1', value: 4650 },
    { label: 'Day 2', value: 2325 },
    { label: 'Today', value: 0, current: true },
    { label: 'Day 4', value: null },
  ];

  async function render(bars: Bar[]): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(BarChart);
    fixture.componentRef.setInput('bars', bars);
    fixture.componentRef.setInput('caption', 'Points per day');
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const heights = (element: HTMLElement): string[] =>
    Array.from(element.querySelectorAll<HTMLElement>('.bar')).map((bar) =>
      bar.classList.contains('empty') ? 'empty' : bar.style.height,
    );

  it('scales the bars to the highest value', async () => {
    expect(heights(await render(days))).toEqual(['110px', '55px', '6px', 'empty']);
  });

  it('writes the formatted values above the bars', async () => {
    const element = await render(days);

    const values = Array.from(element.querySelectorAll('.value')).map((v) => v.textContent.trim());
    expect(values).toEqual(['4,650', '2,325', '0', '–']);
  });

  it('highlights the label of the current period', async () => {
    const element = await render(days);

    expect(element.querySelector('.label.current')?.textContent.trim()).toBe('Today');
  });

  it('repeats the numbers in a table for screen readers', async () => {
    const element = await render(days);

    expect(element.querySelector('caption')?.textContent.trim()).toBe('Points per day');
    const rows = Array.from(element.querySelectorAll('tbody tr')).map((row) =>
      Array.from(row.children).map((cell) => cell.textContent.trim()),
    );
    expect(rows).toEqual([
      ['Day 1', '4,650'],
      ['Day 2', '2,325'],
      ['Today', '0'],
      ['Day 4', 'not yet'],
    ]);
  });

  it('draws minimal bars when every value is zero', async () => {
    expect(heights(await render([{ label: 'Day 1', value: 0 }]))).toEqual(['6px']);
  });
});
