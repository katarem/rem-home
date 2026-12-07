import './i18n';
import './index.css';

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { RouterProvider } from 'react-router/dom';

import { AppProviders } from './app/AppProviders';
import { createAppRouter } from './app/router';
import { applyTheme, readThemePreference, watchSystemTheme } from './features/preferences/theme';

const rootElement = document.getElementById('root');
if (rootElement === null) {
  throw new Error('Missing #root element in index.html');
}

// public/theme.js already set the theme before the first paint; this keeps it in sync from now on.
applyTheme(readThemePreference());
watchSystemTheme();

const router = createAppRouter();

createRoot(rootElement).render(
  <StrictMode>
    <AppProviders>
      <RouterProvider router={router} />
    </AppProviders>
  </StrictMode>,
);
