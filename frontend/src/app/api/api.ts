import { components } from './schema';

/** A response or request type of the HTTP API, by its name in `api/openapi.json`. */
export type ApiType<Name extends keyof components['schemas']> = components['schemas'][Name];

/** A member's Clan Games status towards the points target. */
export type TargetStatus = NonNullable<ApiType<'ClanGamesResultResponse'>['targetStatus']>;
