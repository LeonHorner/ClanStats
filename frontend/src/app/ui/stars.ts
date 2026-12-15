import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/** The stars of an attack (0 to 3), with the count as text for screen readers. */
@Component({
  selector: 'app-stars',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      gap: 1px;
    }
    path {
      fill: none;
      stroke: var(--muted);
      stroke-width: 1.8;
      stroke-linejoin: round;
    }
    .on path {
      fill: var(--star);
      stroke: var(--star-edge);
    }
  `,
  template: `
    @for (on of slots(); track $index) {
      <svg [class.on]="on" width="14" height="14" viewBox="0 0 24 24" aria-hidden="true">
        <path d="M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.3l-5.9 3.3 1.3-6.6-4.9-4.6 6.6-.8z" />
      </svg>
    }
    <span class="visually-hidden" i18n="@@stars.count">{count(), plural,
      =1 {1 star}
      other {{{ count() }} stars}
    }</span>
  `,
})
export class Stars {
  readonly count = input.required<number>();
  protected readonly slots = computed(() => [0, 1, 2].map((index) => index < this.count()));
}
