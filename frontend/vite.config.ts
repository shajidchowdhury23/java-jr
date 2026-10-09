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
        '/api': { target: backend, changeOrigin: true },
        // Live execution output (WebSocket).
        '/ws': { target: backend, changeOrigin: true, ws: true },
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