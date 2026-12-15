import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { PercentPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { playerLink } from '../../core/api-paths';
import { CLOCK } from '../../core/clock';
import { formatDay } from '../../core/dates';
import { findPeriod, neighbors, periodAt } from '../../core/periods';
import { AttackSlot } from '../../ui/attack-slot';
import { Duration } from '../../ui/duration';
import { ErrorState } from '../../ui/error-state';
import { Icon } from '../../ui/icon';
import { Missing } from '../../ui/missing';
import { PeriodSwitcher } from '../../ui/period-switcher';
import { Skeleton } from '../../ui/skeleton';
import { ClanHead } from '../clan/clan-head';
import { ClanPage } from '../clan/clan-page';
import { WarTabs } from './war-tabs';
import { attackSummary, warPhase, warRows } from './wars.logic';
import { WarResult } from './war-result';

/** A clan's wars, regular and Clan War League, one at a time with every attack. */
@Component({
  selector: 'app-wars',
  imports: [
    PercentPipe,
    RouterLink,
    AttackSlot,
    Duration,
    ErrorState,
    Icon,
    Missing,
    PeriodSwitcher,
    Skeleton,
    ClanHead,
    WarTabs,
    WarResult,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './wars.html',
})
export class Wars {
  /** The war's preparation start from the URL; the newest war without it. */
  readonly war = input<string>();

  protected readonly page = inject(ClanPage);
  private readonly locale = inject(LOCALE_ID);
  private readonly now = inject(CLOCK);

  protected readonly title = $localize`:@@nav.clanWar:Clan war`;

  protected readonly wars = httpResource<ApiType<'PageWarResponse'>>(() =>
    this.page.api('/wars?limit=100'),
  );
  private readonly items = computed(() => (this.wars.hasValue() ? this.wars.value().items : []));
  private readonly index = computed(() =>
    findPeriod(this.items(), this.war() ?? null, (war) => war.preparationStartTime),
  );
  protected readonly selected = computed(() => periodAt(this.items(), this.index()));
  protected readonly missing = computed(
    () => this.wars.hasValue() && this.war() !== undefined && this.index() < 0,
  );

  protected readonly details = httpResource<ApiType<'WarDetailsResponse'>>(() => {
    const war = this.selected();
    return war ? this.page.api('/wars/' + war.preparationStartTime) : undefined;
  });

  protected readonly phase = computed(() => {
    const war = this.selected();
    return war ? warPhase(war, this.now()) : null;
  });

  protected readonly period = computed(() => {
    const war = this.selected();
    if (!war) {
      return null;
    }
    return {
      label: $localize`:@@war.against:against ${war.opponent.name}:opponent:`,
      ended: $localize`:@@war.endedOn:Ended on ${formatDay(war.endTime, this.locale)}:date:`,
      ...neighbors(this.items(), this.index(), (item) =>
        this.page.link('/wars/' + item.preparationStartTime),
      ),
    };
  });

  protected readonly rows = computed(() => {
    const war = this.selected();
    return war && this.details.hasValue() ? warRows(this.details.value().participants, war) : [];
  });
  protected readonly attacks = computed(() => {
    const war = this.selected();
    return war && this.details.hasValue()
      ? attackSummary(this.details.value().participants, war)
      : null;
  });
  protected readonly attackColumns = computed(() =>
    Array.from({ length: this.selected()?.attacksPerMember ?? 0 }, (_, index) => index + 1),
  );

  protected readonly previousLabel = $localize`:@@war.previous:Earlier war`;
  protected readonly nextLabel = $localize`:@@war.next:Later war`;
  protected readonly missingTitle = $localize`:@@war.missingTitle:War not found`;
  protected readonly missingText = $localize`:@@war.missingText:ClanStats has no war of this clan that started at this time. Pick another war.`;

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }
}
