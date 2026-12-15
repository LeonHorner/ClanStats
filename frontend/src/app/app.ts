import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { BrandMark } from './ui/brand-mark';
import { Icon } from './ui/icon';
import { Settings } from './layout/settings';
import { NavItem, clanNavigation, isCurrent } from './layout/navigation';
import { tagFromPath } from './core/clan-tag';
import { FAN_CONTENT_POLICY_URL, SOURCE_CODE_URL } from './core/links';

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

  protected readonly navigation = computed(() => {
    const match = /^\/clans\/([^/?#]+)/.exec(this.url());
    return match ? clanNavigation(tagFromPath(match[1])) : null;
  });

  protected readonly settingsOpen = signal(false);
  protected readonly sourceCodeUrl = SOURCE_CODE_URL;
  protected readonly fanContentPolicyUrl = FAN_CONTENT_POLICY_URL;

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
