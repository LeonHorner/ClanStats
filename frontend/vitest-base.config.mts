import { defineConfig } from 'vitest/config';

// Unit tests must be independent: run files and tests in random order.
export default defineConfig({
  test: {
    sequence: {
      shuffle: true,
    },
  },
});
