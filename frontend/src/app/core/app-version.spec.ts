import { appVersion } from './app-version';

const REVISION = '0123456789abcdef0123456789abcdef01234567';
const REPOSITORY = 'https://github.com/LeonHorner/ClanStats';

describe('appVersion', () => {
  it.each(['1.2.0', '10.20.30', '1.3.0-beta.1', '1.3.0-beta.12'])(
    'names the release %s and links its notes',
    (release) => {
      expect(appVersion(release, REVISION)).toEqual({
        name: release,
        url: `${REPOSITORY}/releases/tag/v${release}`,
      });
    },
  );

  it.each([undefined, '', 'latest', '1.2', 'v1.2.0', '1.2.0-rc.1', '1.2.0-beta.1x'])(
    'names the commit when the release is %j',
    (release) => {
      expect(appVersion(release, REVISION)).toEqual({
        name: '0123456',
        url: `${REPOSITORY}/commit/${REVISION}`,
      });
    },
  );

  it.each([undefined, '', '0123456', `${REVISION}8`, `x${REVISION}`])(
    'is unknown without a release and with the revision %j',
    (revision) => {
      expect(appVersion(undefined, revision)).toBeNull();
    },
  );
});
