import {
  ChangeDetectionStrategy,
  Component,
  DOCUMENT,
  afterNextRender,
  computed,
  inject,
  signal,
} from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { Location, ViewportScroller } from '@angular/common';
import { filter, map } from 'rxjs';
import { BrandMark } from './ui/brand-mark';
import { Icon } from './ui/icon';
import { Settings } from './layout/settings';
import { TopBar } from './layout/top-bar';
import { NavItem, clanNavigation, isCurrent } from './layout/navigation';
import { tagFromPath } from './core/clan-tag';
import { SceneService } from './core/scene.service';
import { LanguageSwitch } from './core/language-switch';
import { ClanContext } from './core/clan-context';
import { AppUpdates } from './core/app-updates';
import { RUNNING_VERSION } from './core/running-version';
import { httpResource } from '@angular/common/http';
import { ApiType } from './api/api';
import { FAN_CONTENT_POLICY_URL, FEEDBACK_URL, SOURCE_CODE_URL } from './core/links';

/**
 * The application frame: a sidebar on wide screens, a top bar and a tab bar on phones, and
 * the settings. Clan pages (`/clans/<tag>/...`) get the clan's navigation.
 */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, BrandMark, Icon, Settings],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
  host: {
    '(document:keydown.escape)': 'closeSettings()',
    '(document:click)': 'clicked($event)',
    '(document:visibilitychange)': 'scene.refresh()',
  },
})
export class App {
  private readonly router = inject(Router);

  protected readonly url = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects),
    ),
    // The router starts at "/" and knows the page only after the first navigation. Without the
    // address, every page would show the frame of the start page for a moment.
    { initialValue: inject(Location).path() },
  );

  /** The start page has no navigation, so it uses the top bar instead of the sidebar. */
  protected readonly startPage = computed(() => /^\/?(?:[?#]|$)/.test(this.url()));

  private readonly clanContext = inject(ClanContext);
  protected readonly updates = inject(AppUpdates);

  /** The clan whose navigation is shown: the clan of a clan page, or a player's clan. */
  private readonly clanTag = computed(() => {
    const match = /^\/clans\/([^/?#]+)/.exec(this.url());
    return match ? tagFromPath(match[1]) : this.clanContext.clanTag();
  });
  /** The families, to link a clan's family; asked for once a clan is shown. */
  private readonly families = httpResource<ApiType<'FamilyResponse'>[]>(() =>
    this.clanTag() ? '/api/v1/families' : undefined,
  );
  protected readonly navigation = computed(() => {
    const tag = this.clanTag();
    if (!tag) {
      return null;
    }
    const family = this.families.hasValue()
      ? this.families.value().find((candidate) => candidate.clans.some((clan) => clan.tag === tag))
      : undefined;
    return clanNavigation(tag, family?.id ?? null);
  });

  protected readonly topBar = inject(TopBar);
  protected readonly scene = inject(SceneService);
  private readonly scroller = inject(ViewportScroller);
  private readonly document = inject(DOCUMENT);
  private readonly languageSwitch = inject(LanguageSwitch);

  protected readonly settingsOpen = signal(false);
  /** The button that opened the settings, which gets the focus back. */
  private settingsButton: HTMLElement | null = null;
  protected readonly version = inject(RUNNING_VERSION);
  protected readonly sourceCodeUrl = SOURCE_CODE_URL;
  protected readonly fanContentPolicyUrl = FAN_CONTENT_POLICY_URL;
  protected readonly feedbackUrl = FEEDBACK_URL;

  constructor() {
    this.scene.refresh();
    this.router.events
      .pipe(
        // The first navigation ends while the page starts, maybe after a visitor opened the settings.
        filter((event) => event instanceof NavigationEnd && event.id > 1),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        this.hideSettings();
      });
    afterNextRender(() => {
      this.continueAfterLanguageSwitch();
    });
  }

  protected current(item: NavItem): boolean {
    return isCurrent(item, this.url());
  }

  protected toggleSettings(event: Event): void {
    this.settingsButton = event.currentTarget as HTMLElement;
    if (this.settingsOpen()) {
      this.hideSettings();
    } else {
      this.settingsOpen.set(true);
    }
  }

  protected closeSettings(): void {
    if (this.settingsOpen()) {
      this.hideSettings();
      this.settingsButton?.focus();
    }
  }

  /** Closes the settings on a click next to them. */
  protected clicked(event: Event): void {
    if (!belongsToSettings(event.target)) {
      this.hideSettings();
    }
  }

  /** Closes the settings when the keyboard moves on, so that they never cover the focus. */
  protected settingsLeft(event: FocusEvent): void {
    if (event.relatedTarget && !belongsToSettings(event.relatedTarget)) {
      this.hideSettings();
    }
  }

  private hideSettings(): void {
    this.settingsOpen.set(false);
    this.document.documentElement.removeAttribute('data-settings');
  }

  /**
   * Takes over after a switch of the language, when index.html already shows open settings
   * (`data-settings` on the root element) and the same place on the page.
   */
  private continueAfterLanguageSwitch(): void {
    const view = this.languageSwitch.take();
    if (!view) {
      return;
    }
    this.settingsOpen.set(true);
    this.settingsButton = this.visibleSettingsButton();
    if (view.keyboard) {
      this.document
        .querySelector<HTMLElement>('#settings-panel [aria-current]')
        ?.focus({ preventScroll: true });
    }
  }

  /** The sidebar and the top bar each have a button; the style sheet shows one of them. */
  private visibleSettingsButton(): HTMLElement | null {
    const buttons = this.document.querySelectorAll<HTMLElement>('[aria-controls="settings-panel"]');
    return Array.from(buttons).find((button) => button.getClientRects().length > 0) ?? null;
  }

  /** The start page links to itself, which alone would do nothing. */
  protected scrollToTop(): void {
    if (this.startPage()) {
      this.scroller.scrollToPosition([0, 0]);
    }
  }
}

/** Whether something is part of the settings panel or of a button that opens it. */
function belongsToSettings(target: EventTarget | null): boolean {
  return (
    target instanceof Element &&
    target.closest('#settings-panel, [aria-controls="settings-panel"]') !== null
  );
}
