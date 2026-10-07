import react from '@vitejs/plugin-react';
import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  return {
    plugins: [react()],
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': {
          target: env.VITE_BACKEND_URL || 'http://localhost:8080',
          changeOrigin: true,
        },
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