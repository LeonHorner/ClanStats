import { ChangeDetectionStrategy, Component } from '@angular/core';

/** Start page. The search over the tracked clans follows with the pages of #14. */
@Component({
  selector: 'app-home',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <h1 class="h1">ClanStats</h1>
      <p i18n="@@home.intro">
        Clan Games, wars and donations of your clan, with the history of every member.
      </p>
    </div>
  `,
})
export class Home {}
