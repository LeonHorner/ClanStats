import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { splitMatch } from './home.logic';

/** A text in which the part that matches the search is underlined. */
@Component({
  selector: 'app-match-text',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    mark {
      background: none;
      color: inherit;
      text-decoration: underline;
      text-decoration-thickness: 2px;
      text-underline-offset: 3px;
    }
  `,
  template: `{{ parts().before }}<mark>{{ parts().match }}</mark
    >{{ parts().after }}`,
})
export class MatchText {
  readonly text = input.required<string>();
  readonly query = input.required<string>();

  protected readonly parts = computed(() => splitMatch(this.text(), this.query()));
}
