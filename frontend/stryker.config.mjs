// @ts-check
// Mutation testing of the frontend's logic modules: plain TypeScript without Angular decorators,
// whose specs run without TestBed. Components and services are covered by the component tests in
// `npm run test:ci`, which need the Angular build and are not mutated. Report only, like PIT.
import { globSync, readFileSync } from 'node:fs';

const angularClass = /@(Component|Directive|Injectable|Pipe)\(/;
// Application configuration and constants hold no logic to mutate.
const configuration = /^src\/app\/(app\.[\w.]+|core\/links)\.ts$/;

/** @type {import('@stryker-mutator/api/core').PartialStrykerOptions} */
export default {
  testRunner: 'vitest',
  vitest: { configFile: 'vitest.stryker.config.mts' },
  mutate: globSync('src/app/**/*.ts').filter(
    (file) =>
      !file.endsWith('.spec.ts') &&
      !file.endsWith('.d.ts') &&
      !configuration.test(file) &&
      !angularClass.test(readFileSync(file, 'utf8')),
  ),
  coverageAnalysis: 'perTest',
  reporters: ['clear-text', 'progress', 'html'],
  htmlReporter: { fileName: 'reports/mutation/index.html' },
  thresholds: { high: 80, low: 60, break: null },
  tempDirName: '.stryker-tmp',
};
