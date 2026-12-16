import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests: a real browser against the running app (by default the production
 * images: nginx on :8000 in front of the API). Run them with Docker Compose; see the README.
 *
 * Version note: @playwright/test in package.json is pinned to EXACTLY the version in the
 * Playwright Docker image tag in compose.yml. Upgrade both together.
 */
export default defineConfig({
  testDir: './tests',
  globalSetup: './global-setup.ts',

  // The tests share one database and change data (hide/unhide a show): run them one at a time.
  fullyParallel: false,
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  reporter: 'list',

  use: {
    baseURL: process.env.BASE_URL ?? 'http://localhost:8000',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },

  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
});
