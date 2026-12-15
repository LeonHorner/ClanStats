import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { playerLink } from '../../core/api-paths';
import { formatDay, formatDayRange, formatMonthKey } from '../../core/dates';
import { findPeriod, neighbors, periodAt } from '../../core/periods';
import { Bar, BarChart } from '../../ui/bar-chart';
import { ErrorState } from '../../ui/error-state';
import { Missing } from '../../ui/missing';
import { PeriodSwitcher } from '../../ui/period-switcher';
import { Skeleton } from '../../ui/skeleton';
import { ClanHead } from '../clan/clan-head';
import { ClanPage } from '../clan/clan-page';
import { donationRows, donationTotals, seasonMonth } from './donations.logic';

/** Troops donated and received in a clan, per season and member. */
@Component({
  selector: 'app-donations',
  imports: [
    DecimalPipe,
    RouterLink,
    BarChart,
    ErrorState,
    Missing,
    PeriodSwitcher,
    Skeleton,
    ClanHead,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './donations.html',
})
export class Donations {
  /** The season's month from the URL, `YYYY-MM`; the current season without it. */
  readonly season = input<string>();

  protected readonly page = inject(ClanPage);
  private readonly locale = inject(LOCALE_ID);

  protected readonly title = $localize`:@@nav.donations:Donations`;

  protected readonly seasons = httpResource<ApiType<'DonationSeasonResponse'>[]>(() =>
    this.page.api('/donations/seasons'),
  );
  private readonly items = computed(() =>
    this.seasons.hasValue()
      ? [...this.seasons.value()].sort((a, b) => b.start.localeCompare(a.start))
      : [],
  );
  private readonly index = computed(() =>
    findPeriod(this.items(), this.season() ?? null, seasonMonth),
  );
  protected readonly selected = computed(() => periodAt(this.items(), this.index()));
  protected readonly missing = computed(
    () => this.seasons.hasValue() && this.season() !== undefined && this.index() < 0,
  );

  /** The season's period; a running season ends now, which the API assumes without `to`. */
  private readonly range = computed(() => {
    const season = this.selected();
    if (!season) {
      return null;
    }
    const params = new URLSearchParams({ from: season.start });
    if (season.end) {
      params.set('to', season.end);
    }
    return params;
  });
  protected readonly donations = httpResource<ApiType<'ClanDonationsResponse'>>(() => {
    const range = this.range();
    return range ? this.page.api('/donations?' + range.toString()) : undefined;
  });
  protected readonly history = httpResource<ApiType<'DonationHistoryResponse'>>(() => {
    const range = this.range();
    return range
      ? this.page.api('/donations/history?interval=week&' + range.toString())
      : undefined;
  });

  protected readonly rows = computed(() =>
    this.donations.hasValue() ? donationRows(this.donations.value().members) : [],
  );
  protected readonly totals = computed(() =>
    this.donations.hasValue() ? donationTotals(this.donations.value().members) : null,
  );
  protected readonly bars = computed<Bar[]>(() => {
    if (!this.history.hasValue()) {
      return [];
    }
    const buckets = this.history.value().buckets;
    const running = this.selected()?.end == null;
    return buckets.map((bucket, index) => ({
      label: formatDay(bucket.start, this.locale),
      value: bucket.donated,
      current: running && index === buckets.length - 1,
    }));
  });

  protected readonly period = computed(() => {
    const season = this.selected();
    if (!season) {
      return null;
    }
    return {
      label: formatMonthKey(seasonMonth(season), this.locale),
      detail: season.end
        ? // The end is exclusive: a season up to 1 December ends on 30 November.
          formatDayRange(
            season.start,
            new Date(Date.parse(season.end) - 1).toISOString(),
            this.locale,
          )
        : $localize`:@@donations.runningSince:Running since ${formatDay(season.start, this.locale)}:date:`,
      ...neighbors(this.items(), this.index(), (item) =>
        this.page.link('/donations/' + seasonMonth(item)),
      ),
    };
  });

  protected readonly chartCaption = $localize`:@@donations.chartCaption:Troops donated per week`;
  protected readonly previousLabel = $localize`:@@donations.previous:Earlier season`;
  protected readonly nextLabel = $localize`:@@donations.next:Later season`;
  protected readonly missingTitle = $localize`:@@donations.missingTitle:No season in this month`;
  protected readonly missingText = $localize`:@@donations.missingText:ClanStats has no donations of this clan for this season. Pick another month.`;

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }
}
