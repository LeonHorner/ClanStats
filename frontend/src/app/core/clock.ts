import { InjectionToken } from '@angular/core';

/** The current time. Replaced in tests so that time-dependent views are deterministic. */
export const CLOCK = new InjectionToken<() => Date>('CLOCK', {
  providedIn: 'root',
  factory: () => () => new Date(),
});
