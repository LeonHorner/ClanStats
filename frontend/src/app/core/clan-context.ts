import { Injectable, signal } from '@angular/core';

/**
 * The clan whose navigation pages outside `/clans/<tag>` show, for example a player's page shows
 * the navigation of the player's clan.
 */
@Injectable({ providedIn: 'root' })
export class ClanContext {
  readonly clanTag = signal<string | null>(null);
}
