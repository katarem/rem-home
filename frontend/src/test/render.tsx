import { QueryClient } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { ReactElement } from 'react';
import { createMemoryRouter, MemoryRouter, RouterProvider } from 'react-router';
import { vi, type Mock } from 'vitest';

import { AppProviders } from '@/app/AppProviders';
import { appRoutes } from '@/app/routes';

function createTestQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
}

/** Renders the real route table at `path`, with the app providers and a fresh query cache. */
export function renderRoute(path: string) {
  const router = createMemoryRouter(appRoutes, { initialEntries: [path] });
  const user = userEvent.setup();
  const result = render(
    <AppProviders queryClient={createTestQueryClient()}>
      <RouterProvider router={router} />
    </AppProviders>,
  );
  return { ...result, router, user };
}

/** Renders a component that uses queries/mutations and router links. */
export function renderWithProviders(ui: ReactElement, path = '/') {
  const user = userEvent.setup();
  const result = render(
    <AppProviders queryClient={createTestQueryClient()}>
      <MemoryRouter initialEntries={[path]}>{ui}</MemoryRouter>
    </AppProviders>,
  );
  return { ...result, user };
}

/** Replaces `window.location` (whose methods jsdom does not let us spy on) to capture navigations. */
export function stubLocationAssign(): Mock<(url: string | URL) => void> {
  const assign = vi.fn<(url: string | URL) => void>();
  const { href, origin, protocol, host, hostname, port, pathname, search, hash } = window.location;
  vi.stubGlobal('location', {
    href,
    origin,
    protocol,
    host,
    hostname,
    port,
    pathname,
    search,
    hash,
    assign,
    replace: vi.fn(),
    reload: vi.fn(),
  });
  return assign;
}

/** Sets the CSRF cookie the server issues. */
export function setCsrfCookie(token: string): void {
  document.cookie = `XSRF-TOKEN=${token}`;
}
