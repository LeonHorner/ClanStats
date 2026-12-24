import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  resource,
  signal,
} from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Router, RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { clanApi, clanLink, playerLink } from '../../core/api-paths';
import { ErrorState } from '../../ui/error-state';
import { Icon } from '../../ui/icon';
import { Skeleton } from '../../ui/skeleton';
import { matchClans, matchMembers, parseTag } from './home.logic';

/** Start page: find a clan ClanStats follows or followed, or open a player by tag. */
@Component({
  selector: 'app-home',
  imports: [DecimalPipe, RouterLink, ErrorState, Icon, Skeleton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './home.html',
})
export class Home {
  private readonly router = inject(Router);
  private readonly http = inject(HttpClient);

  protected readonly clans = httpResource<ApiType<'ClanSummaryResponse'>[]>(
    () => '/api/v1/clans?includeFormer=true',
  );
  protected readonly families = httpResource<ApiType<'FamilyResponse'>[]>(() => '/api/v1/families');
  protected readonly query = signal('');
  protected readonly matches = computed(() =>
    this.clans.hasValue() ? matchClans(this.clans.value(), this.query()) : [],
  );
  /**
   * The members of every clan, loaded once someone searches. A clan whose members fail to load is
   * left out, so the others can still be searched.
   */
  private readonly rosters = resource({
    params: () =>
      this.query().trim().length >= 2 && this.clans.hasValue() ? this.clans.value() : undefined,
    loader: async ({ params }) => {
      const results = await Promise.allSettled(
        params.map(async (clan) => ({
          clan,
          members: await firstValueFrom(
            this.http.get<ApiType<'ClanMemberResponse'>[]>(clanApi(clan.tag, '/members')),
          ),
        })),
      );
      return {
        loaded: results.flatMap((result) => (result.status === 'fulfilled' ? [result.value] : [])),
        failed: results.some((result) => result.status === 'rejected'),
      };
    },
  });
  protected readonly memberMatches = computed(() =>
    this.rosters.hasValue() ? matchMembers(this.rosters.value().loaded, this.query()) : [],
  );
  protected readonly searchingMembers = computed(() => this.rosters.isLoading());
  protected readonly membersIncomplete = computed(
    () => this.rosters.hasValue() && this.rosters.value().failed,
  );
  protected readonly searching = computed(() => this.query().trim() !== '');
  protected readonly matchCount = computed(
    () => this.matches().length + this.memberMatches().length,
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
