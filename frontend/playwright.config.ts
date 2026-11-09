import { defineConfig, devices } from '@playwright/test';

const FRONTEND = 'http://localhost:5173';
const BACKEND_HEALTH = 'http://localhost:8080/api/v1/health';

// Set E2E_BASE_URL to run the same tests against an already running deployment (for example the
// Docker Compose stack) instead of starting development servers.
const EXTERNAL_URL = process.env.E2E_BASE_URL;

export default defineConfig({
  testDir: './e2e',
  timeout: 90_000,
  expect: { timeout: 15_000 },
  fullyParallel: false,
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: EXTERNAL_URL ?? FRONTEND,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'], permissions: ['clipboard-read', 'clipboard-write'] },
    },
  ],
  webServer: EXTERNAL_URL
    ? undefined
    : [
        {
          // The tests start their own backend so they control its limits: the many quick runs of a test
          // session would otherwise hit the per-visitor rate limit that exists for real traffic.
          command: 'mvn -q spring-boot:run',
          cwd: '../backend',
          url: BACKEND_HEALTH,
          timeout: 240_000,
          reuseExistingServer: false,
          stderr: 'pipe',
          env: {
            RATE_LIMIT_EXECUTIONS_PER_MINUTE: '6000',
            RATE_LIMIT_LIGHT_PER_MINUTE: '60000',
            MAX_ACTIVE_EXECUTIONS_PER_CLIENT: '20',
          },
        },
        {
          command: 'npm run dev',
          url: FRONTEND,
          timeout: 120_000,
          reuseExistingServer: false,
        },
      ],
});