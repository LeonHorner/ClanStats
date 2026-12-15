import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/** Placeholder lines while data loads, announced once as "Loading". */
@Component({
  selector: 'app-skeleton',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { role: 'status' },
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--space-3);
    }
    .line {
      height: 14px;
      border-radius: var(--radius-pill);
      background: var(--track);
      animation: pulse 1.4s ease-in-out infinite;
    }
    .line:nth-child(3n + 2) {
      width: 70%;
    }
    .line:nth-child(3n + 3) {
      width: 85%;
    }
    @keyframes pulse {
      50% {
        opacity: 0.5;
      }
    }
  `,
  template: `
    <span class="visually-hidden" i18n="@@state.loading">Loading</span>
    @for (line of lines(); track line) {
      <div class="line" aria-hidden="true"></div>
    }
  `,
})
export class Skeleton {
  readonly count = input(3);
  protected readonly lines = computed(() => Array.from({ length: this.count() }, (_, i) => i));
}
