import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ClanPage } from '../clan/clan-page';

export type WarView = 'wars' | 'war-league' | 'raid-weekends';

/**
 * Switches between clan war, Clan War League and Raid Weekend on phones, where the tab bar has
 * one "War" destination for all three. Desktops have a sidebar entry for each.
 */
@Component({
  selector: 'app-war-tabs',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'phone-only' },
  template: `
    <nav class="segmented" aria-label="War views" i18n-aria-label="@@war.views">
      @for (tab of tabs(); track tab.view) {
        <a
          class="segmented-option"
          [routerLink]="tab.link"
          [attr.aria-current]="tab.view === current() ? 'page' : null"
          >{{ tab.label }}</a
        >
      }
    </nav>
  `,
})
export class WarTabs {
  readonly current = input.required<WarView>();
  private readonly page = inject(ClanPage);

  protected readonly tabs = computed(() =>
    (
      [
        ['wars', $localize`:@@war.tabWar:War`],
        ['war-league', $localize`:@@war.tabLeague:League`],
        ['raid-weekends', $localize`:@@war.tabRaids:Raids`],
      ] as const
    ).map(([view, label]) => ({ view, label, link: this.page.link('/' + view) })),
  );
}
