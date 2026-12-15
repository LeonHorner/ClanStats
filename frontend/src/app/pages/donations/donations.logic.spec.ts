import { donationRows, donationTotals, seasonMonth } from './donations.logic';
import { testTag } from '../../testing/tags';

const member = (name: string, donated: number, received: number) => ({
  name,
  tag: testTag(name),
  donated,
  received,
});

describe('donations logic', () => {
  it('names a season by the month it mostly covers', () => {
    expect(seasonMonth({ start: '2026-11-30T05:00:00Z', end: '2026-12-28T05:00:00Z' })).toBe(
      '2026-12',
    );
    expect(seasonMonth({ start: '2026-12-28T05:00:00Z', end: null })).toBe('2027-01');
  });

  it('ranks members by troops donated, then by name', () => {
    const rows = donationRows([
      member('Kiesel', 640, 1310),
      member('Aurora', 2140, 980),
      member('Amsel', 640, 0),
    ]);

    expect(rows).toEqual([
      { rank: 1, name: 'Aurora', tag: testTag('Aurora'), donated: 2140, received: 980 },
      { rank: 2, name: 'Amsel', tag: testTag('Amsel'), donated: 640, received: 0 },
      { rank: 3, name: 'Kiesel', tag: testTag('Kiesel'), donated: 640, received: 1310 },
    ]);
  });

  it('adds up the troops of all members', () => {
    expect(donationTotals([member('Kiesel', 640, 1310), member('Aurora', 2140, 980)])).toEqual({
      donated: 2780,
      received: 2290,
    });
  });
});
