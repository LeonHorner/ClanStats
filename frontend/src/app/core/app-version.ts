import { SOURCE_CODE_URL } from './links';

/** The version of ClanStats that is running, with the page that describes it. */
export interface AppVersion {
  readonly name: string;
  readonly url: string;
}

const RELEASE = /^\d+\.\d+\.\d+(-beta\.\d+)?$/;
const COMMIT = /^[0-9a-f]{40}$/;

/**
 * Names the running version: the release with its notes, or between two releases the commit it was
 * built from. Null if neither is known, as in development.
 */
export function appVersion(
  release: string | undefined,
  revision: string | undefined,
): AppVersion | null {
  if (release && RELEASE.test(release)) {
    return { name: release, url: `${SOURCE_CODE_URL}/releases/tag/v${release}` };
  }
  if (revision && COMMIT.test(revision)) {
    return { name: revision.slice(0, 7), url: `${SOURCE_CODE_URL}/commit/${revision}` };
  }
  return null;
}
