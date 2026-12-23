import assert from 'node:assert/strict';
import { test } from 'node:test';
import { assertApproved, betaVersion } from './release-plugin.mjs';

for (const [type, env] of [
  ['patch', { ALLOW_MINOR: 'false', ALLOW_MAJOR: 'false' }],
  ['minor', {}],
  ['minor', { ALLOW_MINOR: 'true', ALLOW_MAJOR: 'false' }],
  ['major', { ALLOW_MINOR: 'false', ALLOW_MAJOR: 'true' }],
]) {
  test(`allows a ${type} release with ${JSON.stringify(env)}`, () => {
    assert.doesNotThrow(() => assertApproved(type, env));
  });
}

for (const [type, env, input] of [
  ['minor', { ALLOW_MINOR: 'false', ALLOW_MAJOR: 'true' }, /allow_minor/],
  ['major', {}, /allow_major/],
  ['major', { ALLOW_MINOR: 'true', ALLOW_MAJOR: 'false' }, /allow_major/],
  ['major', { ALLOW_MAJOR: 'TRUE' }, /allow_major/],
]) {
  test(`rejects a ${type} release with ${JSON.stringify(env)}`, () => {
    assert.throws(() => assertApproved(type, env), input);
  });
}

test('the first beta of a version has number 1', () => {
  const tags = ['v1.0.0', 'v1.0.0-beta.4', 'v1.1.0-rc.7', 'v11.1.0-beta.9', ''];

  assert.equal(betaVersion('1.1.0', tags, ['']), '1.1.0-beta.1');
});

test('the next beta follows the highest number, not the alphabetically last one', () => {
  const tags = ['v1.1.0-beta.1', 'v1.1.0-beta.10', 'v1.1.0-beta.9'];

  assert.equal(betaVersion('1.1.0', tags, []), '1.1.0-beta.11');
});

test('a commit that already is a beta of the version keeps it', () => {
  const tags = ['v1.1.0-beta.1', 'v1.1.0-beta.2'];

  assert.equal(betaVersion('1.1.0', tags, ['v1.1.0-beta.1']), '1.1.0-beta.1');
});
