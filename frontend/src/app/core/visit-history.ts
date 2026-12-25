import {
  DOCUMENT,
  Injectable,
  PLATFORM_ID,
  computed,
  inject,
  isDevMode,
  signal,
} from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import {
  EMPTY_HISTORY,
  SearchEntry,
  VisitHistory,
  isEmpty,
  parseHistory,
  withClan,
  withSearch,
  withoutSearch,
} from './history.logic';

/** Storage key, also read by the inline script in index.html before the first paint. */
export const HISTORY_STORAGE_KEY = 'clanstats-history';

/**
 * Remembers the visited clans and the results opened from the search, only in this browser. While
 * there is a history, the root element carries `data-returning`.
 *
 * The server does not know the history, so it starts empty: a page that shows it calls
 * {@link load} after it was hydrated.
 */
@Injectable({ providedIn: 'root' })
export class VisitHistoryStore {
  private readonly root = inject(DOCUMENT).documentElement;
  private readonly browser = isPlatformBrowser(inject(PLATFORM_ID));
  private readonly current = signal<VisitHistory>(EMPTY_HISTORY);

  readonly clans = computed(() => this.current().clans);
  readonly searches = computed(() => this.current().searches);
  readonly empty = computed(() => isEmpty(this.current()));

  load(): void {
    if (this.browser) {
      this.show(this.stored() ?? EMPTY_HISTORY);
    }
  }

  visitClan(tag: string): void {
    this.change((history) => withClan(history, tag));
  }

  addSearch(entry: SearchEntry): void {
    this.change((history) => withSearch(history, entry));
  }

  removeSearch(entry: SearchEntry): void {
    this.change((history) => withoutSearch(history, entry));
  }

  clearClans(): void {
    this.change((history) => ({ ...history, clans: [] }));
  }

  clearSearches(): void {
    this.change((history) => ({ ...history, searches: [] }));
  }

  /** Changes what is stored now, because another tab may have added to it. */
  private change(update: (history: VisitHistory) => VisitHistory): void {
    if (!this.browser) {
      return;
    }
    const history = update(this.stored() ?? this.current());
    this.show(history);
    try {
      if (isEmpty(history)) {
        localStorage.removeItem(HISTORY_STORAGE_KEY);
      } else {
        localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(history));
      }
    } catch (error: unknown) {
      // Storage can be disabled; the history then lasts for this visit only.
      if (isDevMode()) {
        console.warn('Visit history not stored', error);
      }
    }
  }

  private show(history: VisitHistory): void {
    this.current.set(history);
    this.root.toggleAttribute('data-returning', !isEmpty(history));
  }

  /** The stored history, or null if storage is disabled. */
  private stored(): VisitHistory | null {
    try {
      return parseHistory(localStorage.getItem(HISTORY_STORAGE_KEY));
    } catch {
      return null;
    }
  }
}
