import {
  ChangeDetectionStrategy,
  Component,
  DOCUMENT,
  afterNextRender,
  computed,
  debounced,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { clanLink, playerLink } from '../../core/api-paths';
import { SearchEntry } from '../../core/history.logic';
import { VisitHistoryStore } from '../../core/visit-history';
import { ErrorState } from '../../ui/error-state';
import { Icon } from '../../ui/icon';
import { Skeleton } from '../../ui/skeleton';
import { ProductName } from '../../layout/top-bar';
import { ClanCard } from './clan-card';
import {
  PlayerAnswer,
  answers,
  clansExcept,
  matchClans,
  matchPlayers,
  playerSearchUrl,
  searchesWithout,
  visitedClans,
} from './home.logic';
import { MatchText } from './match-text';
import { ShowMore } from './show-more';
import { SkyColor } from './sky-color';

const SEARCH_DELAY_MS = 250;
/** Visited clans and searches shown until the visitor asks for all. */
const SHOWN_FIRST = 3;

/**
 * Start page: find a clan ClanStats follows or followed, or a current or former member. Returning
 * visitors see the clans they visited and what they searched for.
 */
@Component({
  selector: 'app-home',
  imports: [
    DecimalPipe,
    NgTemplateOutlet,
    RouterLink,
    ClanCard,
    ErrorState,
    Icon,
    MatchText,
    ProductName,
    ShowMore,
    Skeleton,
    SkyColor,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly router = inject(Router);
  private readonly document = inject(DOCUMENT);
  protected readonly history = inject(VisitHistoryStore);

  protected readonly clans = httpResource<ApiType<'ClanSummaryResponse'>[]>(
    () => '/api/v1/clans?includeFormer=true',
  );
  protected readonly families = httpResource<ApiType<'FamilyResponse'>[]>(() => '/api/v1/families');
  protected readonly query = signal('');
  protected readonly matches = computed(() =>
    this.clans.hasValue() ? matchClans(this.clans.value(), this.query()) : [],
  );
  /** The search text once typing pauses, so that not every key press asks the server. */
  private readonly searchText = debounced(this.query, SEARCH_DELAY_MS);
  protected readonly players = httpResource<ApiType<'PagePlayerSummaryResponse'>>(() =>
    this.searchText.hasValue() ? playerSearchUrl(this.searchText.value()) : undefined,
  );
  /** The latest answer; it stays while the next one loads. */
  private readonly answer = linkedSignal<PlayerAnswer | undefined, PlayerAnswer | undefined>({
    source: () => {
      if (!this.players.hasValue()) {
        return undefined;
      }
      const { items, nextCursor } = this.players.value();
      return { text: this.searchText.value(), players: items, complete: nextCursor === null };
    },
    computation: (latest, previous) => latest ?? previous?.value,
  });
  private readonly awaitingPlayers = computed(
    () =>
      playerSearchUrl(this.query()) !== undefined &&
      (this.searchText.isLoading() || this.players.isLoading()),
  );
  /** While an answer loads, the players already known, so that the results do not come and go. */
  protected readonly playerMatches = computed(() => {
    const known = matchPlayers(this.answer(), this.query());
    if (this.awaitingPlayers()) {
      return known;
    }
    return this.players.hasValue() ? this.players.value().items : [];
  });
  protected readonly searchingPlayers = computed(
    () => this.awaitingPlayers() && !answers(this.answer(), this.query()),
  );
  protected readonly morePlayers = computed(
    () => this.playerMatches().length > 0 && this.answer()?.complete === false,
  );
  protected readonly searching = computed(() => this.query().trim() !== '');
  protected readonly matchCount = computed(
    () => this.matches().length + this.playerMatches().length,
  );

  protected readonly searchLabel = $localize`:@@home.search:Find a clan or player`;
  protected readonly shownFirst = SHOWN_FIRST;
  protected readonly allVisited = signal(false);
  protected readonly allSearches = signal(false);
  protected readonly visited = computed(() =>
    this.clans.hasValue() ? visitedClans(this.clans.value(), this.history.clans()) : [],
  );
  protected readonly shownVisited = computed(() =>
    this.allVisited() ? this.visited() : this.visited().slice(0, SHOWN_FIRST),
  );
  protected readonly searches = computed(() =>
    searchesWithout(this.history.searches(), this.shownVisited()),
  );
  protected readonly shownSearches = computed(() =>
    this.allSearches() ? this.searches() : this.searches().slice(0, SHOWN_FIRST),
  );
  /** The clans that were not visited yet. */
  protected readonly others = computed(() =>
    this.clans.hasValue() ? clansExcept(this.clans.value(), this.history.clans()) : [],
  );

  constructor() {
    // Only now, so that the first rendering matches the page rendered on the server.
    afterNextRender(() => {
      this.history.load();
    });
  }

  protected search(event: Event): void {
    this.query.set((event.target as HTMLInputElement).value);
  }

  /** Enter opens the result if there is only one. */
  protected openOnlyMatch(): void {
    if (this.searchingPlayers() || this.matchCount() !== 1) {
      return;
    }
    const clan = this.matches().at(0);
    const match = clan ?? this.playerMatches()[0];
    const entry: SearchEntry = {
      kind: clan ? 'clan' : 'player',
      tag: match.tag,
      name: match.name,
    };
    this.history.addSearch(entry);
    void this.router.navigateByUrl(this.entryLink(entry));
  }

  protected remember(kind: SearchEntry['kind'], tag: string, name: string): void {
    this.history.addSearch({ kind, tag, name });
  }

  protected again(entry: SearchEntry): void {
    this.history.addSearch(entry);
  }

  protected forget(entry: SearchEntry): void {
    this.history.removeSearch(entry);
    this.focusPage();
  }

  protected clearVisited(): void {
    this.history.clearClans();
    this.allVisited.set(false);
    this.focusPage();
  }

  protected clearSearches(): void {
    this.history.clearSearches();
    this.allSearches.set(false);
    this.focusPage();
  }

  /** Keeps the keyboard focus on the page when the button that had it disappears. */
  private focusPage(): void {
    this.document.getElementById('main')?.focus();
  }

  protected entryLink(entry: SearchEntry): string {
    return entry.kind === 'clan' ? clanLink(entry.tag) : playerLink(entry.tag);
  }

  protected clanLink(tag: string): string {
    return clanLink(tag);
  }

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }
}
