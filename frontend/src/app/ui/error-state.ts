import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

/** Tells that data could not be loaded and offers to try again. */
@Component({
  selector: 'app-error-state',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { role: 'alert' },
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--space-3);
      padding: var(--space-3) var(--space-4);
      border-radius: var(--radius-md);
      background: var(--bad-bg);
      color: var(--bad);
    }
    button {
      border-color: var(--bad);
      background: transparent;
      color: var(--bad);
    }
  `,
  template: `
    <p>{{ message() }}</p>
    <button type="button" class="btn-quiet" (click)="retry.emit()" i18n="@@state.retry">
      Try again
    </button>
  `,
})
export class ErrorState {
  readonly message = input($localize`:@@state.loadFailed:The data could not be loaded.`);
  readonly retry = output();
}
