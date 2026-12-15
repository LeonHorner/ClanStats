import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { ClanPage } from './clan-page';

/** Title of a clan page with the clan's name and tag below it. */
@Component({
  selector: 'app-clan-head',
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
  `,
})
export class ClanHead {
  readonly title = input.required<string>();
  protected readonly page = inject(ClanPage);
}
