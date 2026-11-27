import { defineConfig } from 'vitest/config';

// Used by `ng test` via angular.json → test.options.runnerConfig.
// Few workers: on a busy dev machine spawning one fork per spec file timed out
// ("Timeout waiting for worker to respond").
export default defineConfig({
  test: {
    maxWorkers: 2,
  },
});
