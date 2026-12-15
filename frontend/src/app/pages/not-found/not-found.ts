import { ChangeDetectionStrategy, Component, RESPONSE_INIT, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Shown for addresses that do not exist. Rendered on the server with status 404. */
@Component({
  selector: 'app-not-found',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <h1 class="h1" i18n="@@notFound.title">Page not found</h1>
      <p i18n="@@notFound.text">This address does not exist. Check the link or start over.</p>
      <p><a class="btn" routerLink="/" i18n="@@notFound.home">To the start page</a></p>
    </div>
  `,
})
export class NotFound {
  constructor() {
    const response = inject(RESPONSE_INIT, { optional: true });
    if (response) {
      response.status = 404;
    }
  }
}
