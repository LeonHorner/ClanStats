import { TestBed } from '@angular/core/testing';
import { SwUpdate, UnrecoverableStateEvent, VersionEvent } from '@angular/service-worker';
import { Subject } from 'rxjs';
import { AppUpdates } from './app-updates';

describe('AppUpdates', () => {
  function setUp(isEnabled = true) {
    const versionUpdates = new Subject<VersionEvent>();
    const unrecoverable = new Subject<UnrecoverableStateEvent>();
    TestBed.configureTestingModule({
      providers: [{ provide: SwUpdate, useValue: { isEnabled, versionUpdates, unrecoverable } }],
    });
    const updates = TestBed.inject(AppUpdates);
    const reload = vi.spyOn(updates, 'reload').mockImplementation(() => undefined);
    return { updates, versionUpdates, unrecoverable, reload };
  }

  const version = { hash: 'a', appData: {} };

  it('offers a downloaded version without reloading', () => {
    const { updates, versionUpdates, reload } = setUp();

    versionUpdates.next({ type: 'VERSION_DETECTED', version });
    expect(updates.available()).toBe(false);

    versionUpdates.next({ type: 'VERSION_READY', currentVersion: version, latestVersion: version });
    expect(updates.available()).toBe(true);
    expect(reload).not.toHaveBeenCalled();
  });

  it('reloads when the cached version is broken', () => {
    const { unrecoverable, reload } = setUp();

    unrecoverable.next({ type: 'UNRECOVERABLE_STATE', reason: 'files missing' });

    expect(reload).toHaveBeenCalledOnce();
  });

  it('offers nothing without a service worker', () => {
    const { updates, versionUpdates } = setUp(false);

    versionUpdates.next({ type: 'VERSION_READY', currentVersion: version, latestVersion: version });

    expect(updates.available()).toBe(false);
  });
});
