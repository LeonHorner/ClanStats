import { ChangeDetectionStrategy, Component, effect, inject, input } from '@angular/core';
import { PageMeta } from '../../core/page-meta';
import { Pill } from '../../ui/pill';
import { ClanPage } from './clan-page';

/** Title of a clan page with the clan's name and tag below it, and whether it is no longer followed. */
@Component({
  selector: 'app-clan-head',
  imports: [Pill],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'page-head' },
  template: `
    <h1 class="h1">{{ title() }}</h1>
    <p class="meta">
      @if (page.clan.hasValue()) {
        {{ page.clan.value().name }} ·
      }
      {{ page.tag() }}
    </p>
    @if (page.clan.hasValue() && page.clan.value().formerlyTracked) {
      <div class="pills">
        <app-pill tone="info" i18n="@@clan.formerlyTracked">No longer followed</app-pill>
      </div>
    }
  `,
})
export class ClanHead {
  readonly title = input.required<string>();
  protected readonly page = inject(ClanPage);

  constructor() {
    // Names the clan in the page's title and link preview once it is loaded.
    const meta = inject(PageMeta);
    effect(() => {
      meta.navigation();
      if (!this.page.clan.hasValue()) {
        return;
      }
      const clan = this.page.clan.value();
      const title = this.title();
      meta.set({
        title: `${title} · ${clan.name} · ClanStats`,
        description: $localize`:@@meta.clan:${title}:page: of ${clan.name}:clan: (${clan.tag}:tag:): Clan Games, wars, Raid Weekends and donations with the history of every member.`,
      });
    });
  }
}
