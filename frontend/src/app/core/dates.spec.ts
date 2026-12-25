import {
  formatDate,
  formatDay,
  formatDayRange,
  formatMonth,
  formatMonthKey,
  formatMonthName,
} from './dates';

describe('dates', () => {
  it('names the month of a timestamp in UTC', () => {
    expect(formatMonth('2026-12-22T08:00:00Z', 'en')).toBe('December 2026');
    expect(formatMonth('2026-12-22T08:00:00Z', 'de')).toBe('Dezember 2026');
    expect(formatMonth('2026-11-30T23:30:00-02:00', 'en')).toBe('December 2026');
  });

  it('names the month without the year', () => {
    expect(formatMonthName('2026-11-30T23:30:00-02:00', 'de')).toBe('Dezember');
  });

  it('names the month of a month key', () => {
    expect(formatMonthKey('2026-02', 'en')).toBe('February 2026');
  });

  it('writes a day without the year', () => {
    expect(formatDay('2026-12-28T08:00:00Z', 'en')).toBe('Dec 28');
    expect(formatDay('2026-12-28T08:00:00Z', 'de')).toBe('28. Dez.');
  });

  it('writes a date with the year', () => {
    expect(formatDate('2026-12-28T23:59:00Z', 'en')).toBe('Dec 28, 2026');
    expect(formatDate('2026-12-28T23:59:00Z', 'de')).toBe('28.12.2026');
  });

  it('writes a range of days', () => {
    expect(formatDayRange('2026-12-11T07:00:00Z', '2026-12-14T07:00:00Z', 'en')).toBe(
      'Dec 11\u2009–\u200914',
    );
    expect(formatDayRange('2026-12-11T07:00:00Z', '2026-12-14T07:00:00Z', 'de')).toBe(
      '11.–14. Dez.',
    );
    expect(formatDayRange('2026-11-27T07:00:00Z', '2026-11-30T07:00:00Z', 'en')).toBe(
      'Nov 27\u2009–\u200930',
    );
  });
});
