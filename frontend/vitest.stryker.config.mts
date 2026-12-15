import { globSync, readFileSync } from 'node:fs';
import { defineConfig } from 'vitest/config';

// Runs the specs of logic modules directly with Vitest, for mutation testing (stryker.config.mjs).
// Specs that use TestBed, directly or through the page harness, need the Angular build and run
// only in `npm run test:ci`.
export default defineConfig({
  test: {
    include: globSync('src/app/**/*.spec.ts').filter(
      (spec) => !/TestBed|PageHarness/.test(readFileSync(spec, 'utf8')),
    ),
    globals: true,
    setupFiles: ['@angular/localize/init'],
    sequence: { shuffle: true },
  },
});
