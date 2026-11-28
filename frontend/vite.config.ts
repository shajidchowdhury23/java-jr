import react from '@vitejs/plugin-react';
import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const backend = env.VITE_BACKEND_URL || 'http://localhost:8080';
  return {
    plugins: [react()],
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        // The page's own address is passed on to the backend unchanged (no changeOrigin), so a request
        // from a phone on the same network counts as coming from the same site, not as a foreign one.
        '/api': { target: backend },
        // Live execution output (WebSocket).
        '/ws': { target: backend, ws: true },
      },
    },
    build: {
      // Monaco is large and lazy-loaded; real bundle numbers are measured in Phase 4.
      chunkSizeWarningLimit: 4000,
    },
    test: {
      environment: 'node',
      include: ['src/**/*.test.ts'],
    },
  };
});