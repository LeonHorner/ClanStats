import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { clanLink, playerLink } from '../../core/api-paths';
import { ErrorState } from '../../ui/error-state';
import { Icon } from '../../ui/icon';
import { Skeleton } from '../../ui/skeleton';
import { matchClans, parseTag } from './home.logic';

/** Start page: find a clan ClanStats follows, or open a player by tag. */
@Component({
  selector: 'app-home',
  imports: [DecimalPipe, RouterLink, ErrorState, Icon, Skeleton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './home.html',
})
export class Home {
  private readonly router = inject(Router);

  protected readonly clans = httpResource<ApiType<'ClanSummaryResponse'>[]>(() => '/api/v1/clans');
  protected readonly families = httpResource<ApiType<'FamilyResponse'>[]>(() => '/api/v1/families');
  protected readonly query = signal('');
  protected readonly matches = computed(() =>
    this.clans.hasValue() ? matchClans(this.clans.value(), this.query()) : [],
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
}
