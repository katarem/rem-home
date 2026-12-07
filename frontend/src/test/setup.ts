import '@testing-library/jest-dom/vitest';

import { cleanup } from '@testing-library/react';
import { afterAll, afterEach, beforeAll, beforeEach } from 'vitest';

import { i18n } from '@/i18n';

import { stubColorScheme } from './colorScheme';
import { server } from './server';

beforeAll(() => {
  server.listen({ onUnhandledFrame: 'error' });
});

beforeEach(() => {
  // Tests run in a light system theme unless they stub another one (stubs are undone after each test).
  stubColorScheme('light');
});

afterEach(async () => {
  cleanup();
  server.resetHandlers();
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
  localStorage.clear();
  document.documentElement.className = '';
  await i18n.changeLanguage('en');
});

afterAll(() => {
  server.close();
});
