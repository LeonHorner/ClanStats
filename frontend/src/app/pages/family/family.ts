import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  effect,
  inject,
  input,
} from '@angular/core';
import { PageMeta } from '../../core/page-meta';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { clanLink } from '../../core/api-paths';
import { formatMonth, formatMonthKey } from '../../core/dates';
import { isNotFound } from '../../core/http';
import { ErrorState } from '../../ui/error-state';
import { HistoryChart } from '../../ui/history-chart';
import { Missing } from '../../ui/missing';
import { Skeleton } from '../../ui/skeleton';

/** A family of clans: its clans and their history over the last twelve months. */
@Component({
  selector: 'app-family',
  imports: [DecimalPipe, RouterLink, ErrorState, HistoryChart, Missing, Skeleton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './family.html',
})
export class Family {
  /** The family's id from the URL. */
  readonly familyId = input.required<string>();

  private readonly locale = inject(LOCALE_ID);
  private readonly path = computed(() => '/api/v1/families/' + encodeURIComponent(this.familyId()));

  protected readonly family = httpResource<ApiType<'FamilyResponse'>>(() => this.path());
  protected readonly history = httpResource<ApiType<'FamilyHistoryResponse'>>(
    () => this.path() + '/history',
  );
  protected readonly missing = computed(() => isNotFound(this.family.error()));

  /** Oldest first, as charts read from left to right. */
  protected readonly clanGamesChart = computed(() => {
    const events = this.history.hasValue() ? [...this.history.value().clanGames].reverse() : [];
    return {
      labels: events.map((event) => formatMonth(event.eventStart, this.locale)),
      series: [
        {
          name: $localize`:@@family.clanGamesPoints:Clan Games points`,
          values: events.map((event) => event.totalPoints),
          kind: 'bar' as const,
        },
      ],
    };
  });
  protected readonly membersChart = computed(() => {
    const months = this.history.hasValue() ? [...this.history.value().members].reverse() : [];
    return {
      labels: months.map((month) => formatMonthKey(month.month, this.locale)),
      series: [
        {
          name: $localize`:@@family.members:Members`,
          values: months.map((month) => month.members),
          kind: 'line' as const,
        },
      ],
    };
  });
  protected readonly warsChart = computed(() => {
    const months = this.history.hasValue() ? [...this.history.value().wars].reverse() : [];
    return {
      labels: months.map((month) => formatMonthKey(month.month, this.locale)),
      series: [
        {
          name: $localize`:@@family.wars:Wars`,
          values: months.map((month) => month.wars),
          kind: 'bar' as const,
        },
        {
          name: $localize`:@@family.wins:Victories`,
          values: months.map((month) => month.wins),
          kind: 'line' as const,
        },
      ],
    };
  });

  protected readonly clanGamesCaption = $localize`:@@family.clanGamesCaption:Clan Games points of all clans per event`;
  protected readonly membersCaption = $localize`:@@family.membersCaption:Members of all clans at the end of each month`;
  protected readonly warsCaption = $localize`:@@family.warsCaption:Ended wars and victories per month`;
  protected readonly missingTitle = $localize`:@@family.missingTitle:Clan family not found`;
  protected readonly missingText = $localize`:@@family.missingText:This clan family does not exist. Check the link or pick a clan on the start page.`;

  constructor() {
    const meta = inject(PageMeta);
    effect(() => {
      meta.navigation();
      if (!this.family.hasValue()) {
        return;
      }
      const family = this.family.value();
      meta.set({
        title: `${family.name} · ClanStats`,
        description: $localize`:@@meta.family:The clans of the family ${family.name}:family: with their Clan Games, members and wars of the last twelve months.`,
      });
    });
  }

  protected clanLink(tag: string): string {
    return clanLink(tag);
  }
}
