import { fileURLToPath } from 'node:url';

import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import type { Plugin } from 'vite';
import { defineConfig } from 'vitest/config';

const BASE_PATH_PLACEHOLDER = '__REM_HOME_BASE_PATH__';
const BACKEND_URL = 'http://localhost:8080';

/**
 * In production the backend replaces the placeholder in index.html with the servlet context path.
 * The dev server has no backend in front of index.html, so it serves the app from the root.
 */
function basePathPlaceholder(): Plugin {
  return {
    name: 'rem-home:base-path-placeholder',
    apply: 'serve',
    transformIndexHtml(html) {
      return html.replaceAll(BASE_PATH_PLACEHOLDER, '/');
    },
  };
}

export default defineConfig({
  // Relative asset URLs are resolved against <base href>, so the same build works under any sub-path.
  base: './',
  plugins: [react(), tailwindcss(), basePathPlaceholder()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    proxy: {
      '/api': BACKEND_URL,
      '/logout': BACKEND_URL,
      '/oauth2': BACKEND_URL,
      '/login': BACKEND_URL,
      '/favicon': BACKEND_URL,
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/nodeWebApis.js', './src/test/setup.ts'],
    restoreMocks: true,
    unstubGlobals: true,
  },
});
