import { TestBed } from '@angular/core/testing';
import { HistoryChart } from './history-chart';

describe('HistoryChart', () => {
  it('repeats the values in a table for screen readers', async () => {
    const fixture = TestBed.createComponent(HistoryChart);
    fixture.componentRef.setInput('caption', 'Clan Games points per event');
    fixture.componentRef.setInput('labels', ['Nov 2026', 'Dec 2026']);
    fixture.componentRef.setInput('series', [
      { name: 'Points', values: [4000, null], kind: 'bar' },
      { name: 'Target', values: [1000, 1000], kind: 'line' },
    ]);
    await fixture.whenStable();

    const element = fixture.nativeElement as HTMLElement;
    const text = (selector: string) =>
      Array.from(element.querySelectorAll('table ' + selector)).map((cell) =>
        cell.textContent.trim(),
      );
    expect(text('caption')).toEqual(['Clan Games points per event']);
    expect(text('thead th')).toEqual(['Points', 'Target']);
    expect(text('tbody th')).toEqual(['Nov 2026', 'Dec 2026']);
    expect(text('tbody td')).toEqual(['4,000', '1,000', '–', '1,000']);
  });
});
