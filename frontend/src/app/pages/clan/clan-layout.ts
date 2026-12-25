import { ChangeDetectionStrategy, Component, effect, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { VisitHistoryStore } from '../../core/visit-history';
import { Missing } from '../../ui/missing';
import { ClanPage } from './clan-page';

/** Frame of the pages of one clan: loads the clan and answers 404 for unknown clans. */
@Component({
  selector: 'app-clan-layout',
  imports: [RouterOutlet, Missing],
  providers: [ClanPage],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (page.missing()) {
      <app-missing [title]="missingTitle" [text]="missingText" />
    } @else {
      <router-outlet />
    }
  `,
})
export class ClanLayout {
  protected readonly page = inject(ClanPage);
  protected readonly missingTitle = $localize`:@@clan.missingTitle:Clan not found`;
  protected readonly missingText = $localize`:@@clan.missingText:ClanStats does not follow a clan with this tag. Check the tag or pick a clan on the start page.`;

  constructor() {
    // The start page shows the visited clans first.
    const history = inject(VisitHistoryStore);
    effect(() => {
      if (this.page.clan.hasValue()) {
        history.visitClan(this.page.clan.value().tag);
      }
    });
  }
}
