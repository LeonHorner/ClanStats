import { isTag, tagFromPath } from './clan-tag';

/** Something a visitor opened from the search. */
export interface SearchEntry {
  readonly kind: 'clan' | 'player';
  readonly tag: string;
  readonly name: string;
}

/** What a visitor opened in this browser, the latest first. */
export interface VisitHistory {
  /** Tags of the visited clans. */
  readonly clans: readonly string[];
  readonly searches: readonly SearchEntry[];
}

export const EMPTY_HISTORY: VisitHistory = { clans: [], searches: [] };

/** The oldest entries beyond this number are forgotten. */
export const HISTORY_LIMIT = 20;

export function isEmpty(history: VisitHistory): boolean {
  return history.clans.length === 0 && history.searches.length === 0;
}

export function withClan(history: VisitHistory, tag: string): VisitHistory {
  const others = history.clans.filter((other) => other !== tag);
  return { ...history, clans: [tag, ...others].slice(0, HISTORY_LIMIT) };
}

export function withSearch(history: VisitHistory, entry: SearchEntry): VisitHistory {
  const others = withoutSearch(history, entry).searches;
  return { ...history, searches: [entry, ...others].slice(0, HISTORY_LIMIT) };
}

export function withoutSearch(history: VisitHistory, entry: SearchEntry): VisitHistory {
  return {
    ...history,
    searches: history.searches.filter(
      (other) => other.kind !== entry.kind || other.tag !== entry.tag,
    ),
  };
}

/** Reads a stored history and leaves out everything that is not a valid entry. */
export function parseHistory(text: string | null): VisitHistory {
  let stored: unknown;
  try {
    stored = JSON.parse(text ?? '');
  } catch {
    return EMPTY_HISTORY;
  }
  return {
    clans: list(stored, 'clans').filter(isTagText).map(tagFromPath).slice(0, HISTORY_LIMIT),
    searches: list(stored, 'searches').filter(isSearchEntry).slice(0, HISTORY_LIMIT),
  };
}

function list(stored: unknown, key: string): unknown[] {
  const value = isRecord(stored) ? stored[key] : null;
  return Array.isArray(value) ? value : [];
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function isTagText(value: unknown): value is string {
  return typeof value === 'string' && isTag(value);
}

function isSearchEntry(value: unknown): value is SearchEntry {
  return (
    isRecord(value) &&
    (value['kind'] === 'clan' || value['kind'] === 'player') &&
    isTagText(value['tag']) &&
    typeof value['name'] === 'string'
  );
}
