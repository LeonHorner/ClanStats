import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { Router, NavigationEnd } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { ThemePreference, ThemeService } from '../core/theme.service';
import { languageLinks } from '../core/languages';

interface ThemeOption {
  readonly value: ThemePreference;
  readonly label: string;
}

/** Theme and language choice. Shown in the sidebar on wide screens and in a panel on phones. */
@Component({
  selector: 'app-settings',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'settings' },
  template: `
    <fieldset class="settings-group">
      <legend class="settings-legend" i18n="@@settings.theme">Design</legend>
      <div class="segmented">
        @for (option of themes; track option.value) {
          <label class="segmented-option">
            <input
              type="radio"
              [name]="idPrefix() + '-theme'"
              [value]="option.value"
              [checked]="theme.preference() === option.value"
              (change)="theme.choose(option.value)"
            />
            <span>{{ option.label }}</span>
          </label>
        }
      </div>
    </fieldset>
    <nav class="settings-group" [attr.aria-labelledby]="idPrefix() + '-language'">
      <span class="settings-legend" [id]="idPrefix() + '-language'" i18n="@@settings.language"
        >Language</span
      >
      <ul class="segmented">
        @for (language of languages(); track language.code) {
          <li>
            <a
              class="segmented-option"
              [href]="language.href"
              [attr.hreflang]="language.code"
              [attr.lang]="language.code"
              [attr.aria-current]="language.current ? 'true' : null"
              >{{ language.name }}</a
            >
          </li>
        }
      </ul>
    </nav>
  `,
})
export class Settings {
  /** Makes form names unique when the settings appear more than once on a page. */
  readonly idPrefix = input.required<string>();

  protected readonly theme = inject(ThemeService);
  protected readonly themes: readonly ThemeOption[] = [
    { value: 'light', label: $localize`:@@settings.light:Light` },
    { value: 'dark', label: $localize`:@@settings.dark:Dark` },
    { value: 'system', label: $localize`:@@settings.system:System` },
  ];

  private readonly locale = inject(LOCALE_ID);
  private readonly router = inject(Router);
  private readonly url = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map(() => this.router.url),
    ),
    { initialValue: this.router.url },
  );
  protected readonly languages = computed(() => languageLinks(this.locale, this.url()));
}
