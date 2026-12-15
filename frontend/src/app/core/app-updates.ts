import { DOCUMENT, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { SwUpdate } from '@angular/service-worker';
import { filter } from 'rxjs';

/**
 * Updates of the installed application. The service worker downloads a new version in the
 * background; the visitor decides when to reload, so a page never mixes files of two versions.
 * Only when the cached version is broken (files missing on the server) the page reloads at once.
 */
@Injectable({ providedIn: 'root' })
export class AppUpdates {
  private readonly document = inject(DOCUMENT);
  private readonly ready = signal(false);

  /** Whether a new version is downloaded and waits for a reload. */
  readonly available = this.ready.asReadonly();

  constructor() {
    const updates = inject(SwUpdate);
    if (!updates.isEnabled) {
      return;
    }
    updates.versionUpdates
      .pipe(
        filter((event) => event.type === 'VERSION_READY'),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        this.ready.set(true);
      });
    updates.unrecoverable.pipe(takeUntilDestroyed()).subscribe(() => {
      this.reload();
    });
  }

  /** Loads the page again with the new version. */
  reload(): void {
    this.document.location.reload();
  }
}
