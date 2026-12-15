import { ChangeDetectionStrategy, Component, RESPONSE_INIT, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * Takes the place of a page whose subject does not exist, such as an unknown clan or a period
 * without data. Rendered on the server with status 404.
 */
@Component({
  selector: 'app-missing',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <h1 class="h1">{{ title() }}</h1>
      <p>{{ text() }}</p>
      <p><a class="btn" routerLink="/" i18n="@@notFound.home">To the start page</a></p>
    </div>
  `,
})
export class Missing {
  readonly title = input.required<string>();
  readonly text = input.required<string>();

  constructor() {
    const response = inject(RESPONSE_INIT, { optional: true });
    if (response) {
      response.status = 404;
    }
  }
}
