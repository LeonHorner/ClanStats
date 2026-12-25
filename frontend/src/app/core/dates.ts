/**
 * Dates are written in UTC, the time zone of the game's events, so that pages rendered on the
 * server and in the browser agree. Times of day are written relative to now instead.
 */
function format(timestamp: string, locale: string, options: Intl.DateTimeFormatOptions): string {
  return new Intl.DateTimeFormat(locale, { ...options, timeZone: 'UTC' }).format(
    new Date(timestamp),
  );
}

/** The month of a timestamp, for example "December 2026". */
export function formatMonth(timestamp: string, locale: string): string {
  return format(timestamp, locale, { month: 'long', year: 'numeric' });
}

/** The month of a timestamp without the year, for example "December". */
export function formatMonthName(timestamp: string, locale: string): string {
  return format(timestamp, locale, { month: 'long' });
}

/** The month of a `YYYY-MM` key. */
export function formatMonthKey(month: string, locale: string): string {
  return formatMonth(month, locale);
}

/** A day without the year, for example "Dec 28". */
export function formatDay(timestamp: string, locale: string): string {
  return format(timestamp, locale, { month: 'short', day: 'numeric' });
}

/** A day with the year, for example "Dec 28, 2026". */
export function formatDate(timestamp: string, locale: string): string {
  return format(timestamp, locale, { dateStyle: 'medium' });
}

/** A range of days without the year, for example "Dec 11 – 14". */
export function formatDayRange(start: string, end: string, locale: string): string {
  return new Intl.DateTimeFormat(locale, {
    month: 'short',
    day: 'numeric',
    timeZone: 'UTC',
  }).formatRange(new Date(start), new Date(end));
}
