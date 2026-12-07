import { screen } from '@testing-library/react';
import { delay, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { alice, bob, getMe, getSettings, listApps, problem } from '@/test/api';
import { renderRoute } from '@/test/render';
import { server } from '@/test/server';

describe('RequireAdmin', () => {
  it('shows "not authorized" to users who are not administrators, without the admin area', async () => {
    server.use(getMe(alice));
    renderRoute('/admin/apps');

    expect(await screen.findByRole('heading', { name: 'Not authorized' })).toBeInTheDocument();
    expect(
      screen.queryByRole('navigation', { name: 'Administration sections' }),
    ).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Back to home' })).toHaveAttribute('href', '/');
  });

  it('opens the applications section when an administrator goes to /admin', async () => {
    server.use(getMe(bob), listApps([]));
    const { router } = renderRoute('/admin');

    expect(await screen.findByRole('heading', { name: 'Applications' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/admin/apps');
    expect(screen.getByRole('navigation', { name: 'Administration sections' })).toBeInTheDocument();
  });

  it('lets administrators open the settings section', async () => {
    server.use(
      getMe(bob),
      getSettings({ welcomeMessage: '', wallpaperUrl: null, faviconUrl: null }),
    );
    renderRoute('/admin/settings');

    expect(await screen.findByRole('heading', { name: 'Settings', level: 1 })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Settings' })).toHaveAttribute('aria-current', 'page');
  });

  it('shows a loading state while the user is being checked', async () => {
    server.use(
      getMe(async () => {
        await delay('infinite');
        return HttpResponse.json(bob);
      }),
    );
    renderRoute('/admin');

    expect(await screen.findByRole('status')).toHaveTextContent('Loading…');
  });

  it('shows an error with retry when the user cannot be loaded', async () => {
    let attempts = 0;
    server.use(
      getMe(() => {
        attempts += 1;
        return attempts === 1 ? problem(500) : HttpResponse.json(alice);
      }),
    );
    const { user } = renderRoute('/admin');

    await user.click(await screen.findByRole('button', { name: 'Retry' }));

    expect(await screen.findByRole('heading', { name: 'Not authorized' })).toBeInTheDocument();
  });
});
