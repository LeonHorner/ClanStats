/** Month of a timestamp in UTC as `YYYY-MM`, the key of monthly periods in URLs. */
export function monthKey(timestamp: string): string {
  return timestamp.slice(0, 7);
}

/** Days and hours of a duration in seconds, rounded down to the hour. */
export function splitDuration(seconds: number): { days: number; hours: number } {
  const hours = Math.max(0, Math.floor(seconds / 3600));
  return { days: Math.floor(hours / 24), hours: hours % 24 };
}

/** Links to the neighbors of an item in a list ordered from newest to oldest. */
export function neighbors<T>(
  items: readonly T[],
  index: number,
  link: (item: T) => string,
): { previous: string | null; next: string | null } {
  return {
    previous: index >= 0 && index + 1 < items.length ? link(items[index + 1]) : null,
    next: index > 0 ? link(items[index - 1]) : null,
  };
}

/**
 * Index of the period a URL names in a list ordered from newest to oldest: the newest without a
 * key, -1 if there is no such period.
 */
export function findPeriod<T>(
  items: readonly T[],
  key: string | null,
  keyOf: (item: T) => string,
): number {
  if (key === null) {
    return items.length > 0 ? 0 : -1;
  }
  return items.findIndex((item) => keyOf(item) === key);
}

/** The period at an index from {@link findPeriod}, or null for -1. */
export function periodAt<T>(items: readonly T[], index: number): T | null {
  return index < 0 ? null : (items.at(index) ?? null);
}
