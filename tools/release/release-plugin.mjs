// semantic-release plugin for the inputs of the Release workflow: approves minor and major
// releases, derives the version of a beta and hands version and notes to later workflow steps.
import { execFileSync } from 'node:child_process';
import { appendFileSync, writeFileSync } from 'node:fs';

// Patch releases are always allowed, minor releases unless switched off, major releases only
// when switched on.
export function assertApproved(type, { ALLOW_MINOR = 'true', ALLOW_MAJOR = 'false' }) {
  if (type === 'minor' && ALLOW_MINOR !== 'true') {
    throw new Error('This is a minor release. Start the workflow with allow_minor to approve it.');
  }
  if (type === 'major' && ALLOW_MAJOR !== 'true') {
    throw new Error('This is a major release. Start the workflow with allow_major to approve it.');
  }
}

// The next beta of a version. A commit that already is a beta of this version keeps it, so a
// failed run can be repeated.
export function betaVersion(version, tags, tagsOnCommit) {
  const numbers = names =>
    names
      .filter(name => name.startsWith(`v${version}-beta.`))
      .map(name => name.slice(`v${version}-beta.`.length))
      .filter(number => /^[1-9]\d*$/.test(number))
      .map(Number);
  const published = numbers(tagsOnCommit);
  const number = published.length > 0 ? Math.max(...published) : Math.max(0, ...numbers(tags)) + 1;
  return `${version}-beta.${number}`;
}

function releaseVersion({ nextRelease, env, cwd }) {
  if (env.CHANNEL !== 'beta') {
    return nextRelease.version;
  }
  // The absolute path (of the GitHub runner) keeps another git on PATH from running instead.
  const tags = (...filter) =>
    execFileSync('/usr/bin/git', ['tag', '--list', ...filter, 'v*'], { cwd, encoding: 'utf8' }).split('\n');
  return betaVersion(nextRelease.version, tags(), tags('--points-at', 'HEAD'));
}

export function verifyRelease(_config, context) {
  assertApproved(context.nextRelease.type, context.env);
  if (context.env.GITHUB_OUTPUT) {
    appendFileSync(context.env.GITHUB_OUTPUT, `version=${releaseVersion(context)}\n`);
  }
}

export async function generateNotes(config, context) {
  const generator = await import('@semantic-release/release-notes-generator');
  const version = releaseVersion(context);
  const nextRelease = { ...context.nextRelease, version, gitTag: `v${version}` };
  const notes = await generator.generateNotes(config, { ...context, nextRelease });
  if (context.env.RELEASE_NOTES_FILE) {
    writeFileSync(context.env.RELEASE_NOTES_FILE, notes);
  }
  return notes;
}
