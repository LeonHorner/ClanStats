import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { Router, NavigationEnd } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { ThemePreference, ThemeService } from '../core/theme.service';
import { ScenePreference } from '../core/scene.logic';
import { SceneService } from '../core/scene.service';
import { languageLinks } from '../core/languages';
import { LanguageSwitch } from '../core/language-switch';

interface ThemeOption {
  readonly value: ThemePreference;
  readonly label: string;
}

interface SceneOption {
  readonly value: ScenePreference;
  readonly label: string;
}

/** The choice of the theme, the language and, on the start page, its scene. */
@Component({
  selector: 'app-settings',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [NgTemplateOutlet],
  host: { class: 'settings' },
  template: `
    <fieldset class="settings-group">
      <legend class="settings-legend" i18n="@@settings.theme">Design</legend>
      <div class="theme-options">
        @for (option of themes; track option.value) {
          <label class="theme-option">
            <input
              type="radio"
              name="theme"
              [value]="option.value"
              [checked]="theme.preference() === option.value"
              (change)="theme.choose(option.value)"
            />
            <span class="theme-preview" aria-hidden="true">
              @if (option.value !== 'dark') {
                <ng-container
                  [ngTemplateOutlet]="miniature"
                  [ngTemplateOutletContext]="{ look: 'miniature-light' }"
                />
              }
              @if (option.value !== 'light') {
                <ng-container
                  [ngTemplateOutlet]="miniature"
                  [ngTemplateOutletContext]="{ look: 'miniature-dark' }"
                />
              }
            </span>
            <span>{{ option.label }}</span>
          </label>
        }
      </div>
    </fieldset>
    @if (startPage()) {
      <fieldset class="settings-group">
        <legend class="settings-legend" i18n="@@settings.scene">Cover picture</legend>
        <div class="segmented">
          @for (option of scenes; track option.value) {
            <label class="segmented-option">
              <input
                type="radio"
                name="scene"
                [value]="option.value"
                [checked]="scene.preference() === option.value"
                (change)="scene.choose(option.value)"
              />
              <span>{{ option.label }}</span>
            </label>
          }
        </div>
      </fieldset>
    }
    <nav class="settings-group" aria-labelledby="settings-language">
      <span class="settings-legend" id="settings-language" i18n="@@settings.language"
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
              (click)="switchLanguage($event)"
              >{{ language.name }}</a
            >
          </li>
        }
      </ul>
    </nav>

    <ng-template #miniature let-look="look">
      <span class="miniature" [class]="look">
        <span class="miniature-side"></span>
        <span class="miniature-page"><span class="miniature-card"></span></span>
      </span>
    </ng-template>
  `,
})
export class Settings {
  /** Whether the start page is open, the only one with a scene to choose. */
  readonly startPage = input(false);

  protected readonly theme = inject(ThemeService);
  protected readonly themes: readonly ThemeOption[] = [
    { value: 'light', label: $localize`:@@settings.light:Light` },
    { value: 'dark', label: $localize`:@@settings.dark:Dark` },
    { value: 'system', label: $localize`:@@settings.system:System` },
  ];

  protected readonly scene = inject(SceneService);
  protected readonly scenes: readonly SceneOption[] = [
    { value: 'clock', label: $localize`:@@settings.sceneClock:By time of day` },
    { value: 'theme', label: $localize`:@@settings.sceneTheme:Like the design` },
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

  private readonly languageSwitch = inject(LanguageSwitch);

  /** Leaves the switch to the link itself and only keeps the view for the page it opens. */
  protected switchLanguage(event: Event): void {
    this.languageSwitch.remember(event.currentTarget as HTMLAnchorElement);
  }
}
