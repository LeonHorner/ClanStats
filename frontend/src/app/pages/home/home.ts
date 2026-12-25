import {
  ChangeDetectionStrategy,
  Component,
  computed,
  debounced,
  inject,
  signal,
} from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { clanLink, playerLink } from '../../core/api-paths';
import { ErrorState } from '../../ui/error-state';
import { Icon } from '../../ui/icon';
import { Skeleton } from '../../ui/skeleton';
import { matchClans, parseTag, playerSearchUrl } from './home.logic';

const SEARCH_DELAY_MS = 250;

/** Start page: find a clan ClanStats follows or followed, or a current or former member. */
@Component({
  selector: 'app-home',
  imports: [DecimalPipe, RouterLink, ErrorState, Icon, Skeleton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './home.html',
})
export class Home {
  private readonly router = inject(Router);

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
  protected readonly playerMatches = computed(() =>
    this.players.hasValue() && !this.searchingPlayers() ? this.players.value().items : [],
  );
  protected readonly searchingPlayers = computed(
    () =>
      playerSearchUrl(this.query()) !== undefined &&
      (this.searchText.isLoading() || this.players.isLoading()),
  );
  protected readonly morePlayers = computed(
    () => this.playerMatches().length > 0 && this.players.value()?.nextCursor !== null,
  );
  protected readonly searching = computed(() => this.query().trim() !== '');
  protected readonly matchCount = computed(
    () => this.matches().length + this.playerMatches().length,
  );
  protected readonly playerTagInvalid = signal(false);

  protected search(event: Event): void {
    this.query.set((event.target as HTMLInputElement).value);
  }

  protected openPlayer(event: SubmitEvent, input: HTMLInputElement): void {
    event.preventDefault();
    const tag = parseTag(input.value);
    this.playerTagInvalid.set(tag === null);
    if (tag !== null) {
      void this.router.navigateByUrl(playerLink(tag));
    }
  }

  protected clanLink(tag: string): string {
    return clanLink(tag);
  }

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }
}
