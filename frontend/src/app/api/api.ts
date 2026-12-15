import { components } from './schema';

/** A response or request type of the HTTP API, by its name in `api/openapi.json`. */
export type ApiType<Name extends keyof components['schemas']> = components['schemas'][Name];
