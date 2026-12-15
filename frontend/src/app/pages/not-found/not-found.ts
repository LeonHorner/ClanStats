import { ChangeDetectionStrategy, Component } from '@angular/core';
import { Missing } from '../../ui/missing';

/** Shown for addresses that do not exist. Rendered on the server with status 404. */
@Component({
  selector: 'app-not-found',
  imports: [Missing],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-missing [title]="title" [text]="text" />`,
})
export class NotFound {
  protected readonly title = $localize`:@@notFound.title:Page not found`;
  protected readonly text = $localize`:@@notFound.text:This address does not exist. Check the link or start over.`;
}
