import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { BrandMark } from './ui/brand-mark';
import { Icon } from './ui/icon';
import { Settings } from './layout/settings';
import { NavItem, clanNavigation, isCurrent } from './layout/navigation';
import { tagFromPath } from './core/clan-tag';
import { ClanContext } from './core/clan-context';
import { AppUpdates } from './core/app-updates';
import { RUNNING_VERSION } from './core/running-version';
import { httpResource } from '@angular/common/http';
import { ApiType } from './api/api';
import { FAN_CONTENT_POLICY_URL, FEEDBACK_URL, SOURCE_CODE_URL } from './core/links';

/**
 * The application frame: a sidebar on wide screens; a top bar, a settings panel and a tab bar on
 * phones. Clan pages (`/clans/<tag>/...`) get the clan's navigation.
 */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, BrandMark, Icon, Settings],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
  host: { '(document:keydown.escape)': 'closeSettings()' },
})
export class App {
  private readonly router = inject(Router);

  protected readonly url = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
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

  protected readonly settingsOpen = signal(false);
  protected readonly version = inject(RUNNING_VERSION);
  protected readonly sourceCodeUrl = SOURCE_CODE_URL;
  protected readonly fanContentPolicyUrl = FAN_CONTENT_POLICY_URL;
  protected readonly feedbackUrl = FEEDBACK_URL;

  constructor() {
    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        this.settingsOpen.set(false);
      });
  }

  protected current(item: NavItem): boolean {
    return isCurrent(item, this.url());
  }

  protected toggleSettings(): void {
    this.settingsOpen.update((open) => !open);
  }

  protected closeSettings(): void {
    this.settingsOpen.set(false);
  }
}
