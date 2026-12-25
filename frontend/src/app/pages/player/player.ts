import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  LOCALE_ID,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { clanLink, playerApi } from '../../core/api-paths';
import { ClanContext } from '../../core/clan-context';
import { PageMeta } from '../../core/page-meta';
import { isTag, tagFromPath } from '../../core/clan-tag';
import { CLOCK } from '../../core/clock';
import { formatDate, formatDay, formatMonth } from '../../core/dates';
import { isNotFound } from '../../core/http';
import { AttackSlot } from '../../ui/attack-slot';
import { ErrorState } from '../../ui/error-state';
import { HistoryChart, HistorySeries } from '../../ui/history-chart';
import { LateJoinHint } from '../../ui/late-join-hint';
import { Missing } from '../../ui/missing';
import { ProgressBar } from '../../ui/progress-bar';
import { Skeleton } from '../../ui/skeleton';
import { TargetStatusPill } from '../../ui/target-status';
import { averagePoints, eventProgress } from '../clan-games/clan-games.logic';
import { donationTotals } from '../donations/donations.logic';
import { WarResult } from '../wars/war-result';
import { playerWarRows } from './player.logic';

/** Earlier events listed until the visitor asks for all, about a year. */
const EARLIER_SHOWN = 11;

/** A player's page: Clan Games, wars and donations in the player's clans. */
@Component({
  selector: 'app-player',
  imports: [
    DecimalPipe,
    RouterLink,
    AttackSlot,
    ErrorState,
    HistoryChart,
    LateJoinHint,
    Missing,
    ProgressBar,
    Skeleton,
    TargetStatusPill,
    WarResult,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './player.html',
})
export class Player {
  /** The player's tag from the URL, without `#`. */
  readonly playerTag = input.required<string>();

  private readonly locale = inject(LOCALE_ID);
  private readonly now = inject(CLOCK);

  private readonly valid = computed(() => isTag(this.playerTag()));
  protected readonly tag = computed(() => tagFromPath(this.playerTag()));
  private api(path = ''): string | undefined {
    return this.valid() ? playerApi(this.tag(), path) : undefined;
  }

  protected readonly player = httpResource<ApiType<'PlayerResponse'>>(() => this.api());
  protected readonly clanGames = httpResource<ApiType<'PagePlayerClanGamesSeasonResponse'>>(() =>
    this.api('/clan-games?limit=100'),
  );
  protected readonly wars = httpResource<ApiType<'PagePlayerWarResponse'>>(() =>
    this.api('/wars?limit=10'),
  );
  protected readonly donations = httpResource<ApiType<'PlayerDonationsResponse'>>(() =>
    this.api('/donations'),
  );

  protected readonly donationHistory = httpResource<ApiType<'DonationHistoryResponse'>>(() =>
    this.api('/donations/history?interval=month'),
  );
  protected readonly donationChart = computed(() => {
    const buckets = this.donationHistory.hasValue() ? this.donationHistory.value().buckets : [];
    return {
      labels: buckets.map((bucket) => formatMonth(bucket.start, this.locale)),
      series: [
        {
          name: $localize`:@@donations.donatedColumn:Donated`,
          values: buckets.map((bucket) => bucket.donated),
          kind: 'bar' as const,
        },
        {
          name: $localize`:@@donations.receivedColumn:Received`,
          values: buckets.map((bucket) => bucket.received),
          kind: 'line' as const,
        },
      ],
    };
  });

  protected readonly missing = computed(() => !this.valid() || isNotFound(this.player.error()));

  protected readonly clan = computed(() =>
    this.player.hasValue() ? (this.player.value().clan ?? null) : null,
  );
  protected readonly events = computed(() =>
    this.clanGames.hasValue() ? this.clanGames.value().items : [],
  );
  protected readonly latest = computed(() => {
    const event = this.events().at(0);
    if (!event) {
      return null;
    }
    const progress = eventProgress(event.start, event.end, this.now());
    return {
      event,
      label: formatMonth(event.start, this.locale),
      detail: progress.running
        ? $localize`:@@clanGames.dayOf:Day ${progress.day}:day: of ${progress.days}:days:`
        : $localize`:@@clanGames.endedOn:Ended on ${formatDay(event.end, this.locale)}:date:`,
    };
  });
  protected readonly earlier = computed(() =>
    this.events()
      .slice(1)
      .map((event) => ({ ...event, label: formatMonth(event.start, this.locale) })),
  );
  protected readonly allEarlier = signal(false);
  protected readonly shownEarlier = computed(() =>
    this.allEarlier() ? this.earlier() : this.earlier().slice(0, EARLIER_SHOWN),
  );
  protected readonly totals = computed(() => {
    const events = this.events();
    return {
      points: events.reduce((sum, event) => sum + event.points, 0),
      average: averagePoints(events) ?? 0,
    };
  });
  protected readonly chart = computed(() => {
    const events = [...this.events()].reverse();
    const series: HistorySeries[] = [
      { name: this.pointsLabel, values: events.map((event) => event.points), kind: 'bar' },
    ];
    if (events.some((event) => event.target != null)) {
      series.push({
        name: this.targetLabel,
        values: events.map((event) => event.target ?? null),
        kind: 'line',
      });
    }
    return { labels: events.map((event) => formatMonth(event.start, this.locale)), series };
  });
  protected readonly warRows = computed(() =>
    this.wars.hasValue() ? playerWarRows(this.wars.value().items) : [],
  );
  protected readonly donated = computed(() =>
    this.donations.hasValue() ? donationTotals(this.donations.value().days) : null,
  );
  protected readonly donationMonth = computed(() =>
    this.donations.hasValue() ? formatMonth(this.donations.value().from, this.locale) : '',
  );

  protected readonly pointsLabel = $localize`:@@player.points:Points`;
  protected readonly targetLabel = $localize`:@@player.target:Target`;
  protected readonly chartCaption = $localize`:@@player.chartCaption:Clan Games points per event`;
  protected readonly missingTitle = $localize`:@@player.missingTitle:Player not found`;
  protected readonly missingText = $localize`:@@player.missingText:ClanStats knows no player with this tag. Players appear once they are members of a clan that ClanStats follows.`;
  protected readonly donationCaption = $localize`:@@player.donationCaption:Troops donated and received per month`;
  protected readonly progressLabel = $localize`:@@player.progress:Progress to the target`;

  constructor() {
    // Shows the navigation of the player's clan while the page is open.
    const context = inject(ClanContext);
    effect(() => {
      context.clanTag.set(this.clan()?.tag ?? null);
    });
    inject(DestroyRef).onDestroy(() => {
      context.clanTag.set(null);
    });

    const meta = inject(PageMeta);
    effect(() => {
      meta.navigation();
      if (!this.player.hasValue()) {
        return;
      }
      const player = this.player.value();
      meta.set({
        title: `${player.name} · ClanStats`,
        description: player.clan
          ? $localize`:@@meta.playerInClan:Clan Games, wars and donations of ${player.name}:player: (${player.tag}:tag:) in ${player.clan.name}:clan:.`
          : $localize`:@@meta.player:Clan Games, wars and donations of ${player.name}:player: (${player.tag}:tag:).`,
      });
    });
  }

  protected clanLink(tag: string): string {
    return clanLink(tag);
  }

  protected date(timestamp: string): string {
    return formatDate(timestamp, this.locale);
  }

  protected day(timestamp: string): string {
    return formatDay(timestamp, this.locale);
  }

  protected role(role: string): string {
    switch (role) {
      case 'leader':
        return $localize`:@@role.leader:Leader`;
      case 'co_leader':
        return $localize`:@@role.coLeader:Co-leader`;
      case 'elder':
        return $localize`:@@role.elder:Elder`;
      default:
        return $localize`:@@role.member:Member`;
    }
  }
}
