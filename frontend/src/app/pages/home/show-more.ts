import { ChangeDetectionStrategy, Component, input, model } from '@angular/core';
import { Icon } from '../../ui/icon';

/** Ends a shortened list with a line and a button that shows all entries, or fewer again. */
@Component({
  selector: 'app-show-more',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    button {
      display: flex;
      align-items: center;
      gap: var(--space-4);
      width: 100%;
      min-height: var(--touch);
      padding: 0;
      border: 0;
      border-radius: var(--radius-md);
      background: none;
      color: var(--accent);
      font-size: 14px;
      font-weight: 600;
      cursor: pointer;
    }
    button::before,
    button::after {
      flex: 1;
      height: 1px;
      background: var(--border);
      content: '';
    }
    .label {
      display: inline-flex;
      align-items: center;
      gap: var(--space-1);
    }
    button:hover .label {
      text-decoration: underline;
    }
  `,
  template: `
    <button
      type="button"
      [attr.aria-controls]="list()"
      [attr.aria-describedby]="heading()"
      [attr.aria-expanded]="expanded()"
      (click)="expanded.set(!expanded())"
    >
      <span class="label">
        @if (expanded()) {
          <ng-container i18n="@@home.showFewer">Show fewer</ng-container>
          <app-icon name="up" [size]="18" />
        } @else {
          <ng-container i18n="@@home.showAll">Show all {{ total() }}</ng-container>
          <app-icon name="down" [size]="18" />
        }
      </span>
    </button>
  `,
})
export class ShowMore {
  readonly total = input.required<number>();
  /** Id of the list the button belongs to. */
  readonly list = input.required<string>();
  /** Id of the heading that says what is listed. */
  readonly heading = input.required<string>();
  readonly expanded = model.required<boolean>();
}
