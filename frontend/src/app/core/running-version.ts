import { InjectionToken, TransferState, inject, makeStateKey } from '@angular/core';
import { AppVersion } from './app-version';

/** Key under which the server hands the running version to the browser. */
export const RUNNING_VERSION_STATE = makeStateKey<AppVersion | null>('version');

/**
 * The version of ClanStats that is running, or null if unknown. Only the server knows it
 * (`app.config.server.ts`); the browser takes it from the rendered page.
 */
export const RUNNING_VERSION = new InjectionToken<AppVersion | null>('RUNNING_VERSION', {
  factory: () => inject(TransferState).get(RUNNING_VERSION_STATE, null),
});
