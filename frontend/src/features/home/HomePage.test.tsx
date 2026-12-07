import { screen, within } from '@testing-library/react';
import { delay, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';
import {
  aHomeApp,
  alice,
  bob,
  getHome,
  getMe,
  listApps,
  problem,
  type HomeResponse,
} from '@/test/api';
import { renderRoute } from '@/test/render';
import { server } from '@/test/server';

const home: HomeResponse = {
  welcomeMessage: 'Welcome home, {name}!',
  wallpaperUrl: 'api/images/0193a1b2-0000-7000-8000-0000000000ff',
  apps: [
    aHomeApp({ id: '1', name: 'Public', url: 'https://public.example.com', openInNewTab: false }),
    aHomeApp({
      id: '2',
      name: 'Jellyfin',
      url: 'https://jellyfin.example.com',
      openInNewTab: true,
      iconUrl: 'api/images/0193a1b2-0000-7000-8000-000000000002',
    }),
  ],
};

describe('HomePage', () => {
  it('shows the welcome message with the user name, the allowed apps and the wallpaper', async () => {
    server.use(getMe(alice), getHome(home));
    const { container } = renderRoute('/');

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent(
      'Welcome home, Alice!',
    );
    const apps = within(screen.getByRole('region', { name: 'Applications' })).getAllByRole('link');
    expect(apps.map((app) => app.getAttribute('href'))).toEqual([
      'https://public.example.com',
      'https://jellyfin.example.com',
    ]);
    expect(container.firstElementChild).toHaveAttribute(
      'style',
      'background-image: url("api/images/0193a1b2-0000-7000-8000-0000000000ff");',
    );
  });

  it('opens apps in the same tab unless the app is configured to open in a new tab', async () => {
    server.use(getMe(alice), getHome(home));
    renderRoute('/');

    const sameTab = await screen.findByRole('link', { name: 'Public' });
    expect(sameTab).not.toHaveAttribute('target');
    expect(sameTab).not.toHaveAttribute('rel');

    const newTab = screen.getByRole('link', { name: 'Jellyfin (opens in a new tab)' });
    expect(newTab).toHaveAttribute('target', '_blank');
    expect(newTab).toHaveAttribute('rel', 'noopener noreferrer');
  });

  it('uses the default greeting and background when the administrator set none', async () => {
    server.use(getMe(alice), getHome({ ...home, welcomeMessage: '', wallpaperUrl: null }));
    const { container } = renderRoute('/');

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('Welcome, Alice!');
    expect(container.firstElementChild?.getAttribute('style')).toBeNull();
  });

  it('shows the avatar menu with logout, without administration or account for a regular user', async () => {
    server.use(getMe(alice), getHome(home));
    const { user } = renderRoute('/');

    const avatar = await screen.findByRole('button', { name: 'User menu' });
    expect(within(screen.getByRole('banner')).getByText('A')).toBeInTheDocument();
    await user.click(avatar);

    const menu = screen.getByRole('menu');
    expect(within(menu).getByRole('menuitem', { name: 'Log out' })).toBeInTheDocument();
    expect(
      within(menu).queryByRole('menuitem', { name: 'Administration' }),
    ).not.toBeInTheDocument();
    expect(within(menu).queryByRole('menuitem', { name: 'Account' })).not.toBeInTheDocument();
  });

  it('shows the administration and account items to an administrator with an account page', async () => {
    server.use(getMe(bob), getHome(home));
    const { user } = renderRoute('/');

    await user.click(await screen.findByRole('button', { name: 'User menu' }));

    const menu = screen.getByRole('menu');
    expect(within(menu).getByRole('menuitem', { name: 'Administration' })).toHaveAttribute(
      'href',
      '/admin',
    );
    expect(within(menu).getByRole('menuitem', { name: 'Account' })).toHaveAttribute(
      'href',
      'https://auth.example.com/settings',
    );
  });

  it('goes to the administration area from the menu', async () => {
    server.use(getMe(bob), getHome(home), listApps([]));
    const { user, router } = renderRoute('/');

    await user.click(await screen.findByRole('button', { name: 'User menu' }));
    await user.click(screen.getByRole('menuitem', { name: 'Administration' }));

    expect(await screen.findByRole('heading', { name: 'Applications' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/admin/apps');
  });

  it('shows a loading state while the apps are being fetched', async () => {
    server.use(
      getMe(alice),
      getHome(async () => {
        await delay('infinite');
        return HttpResponse.json(home);
      }),
    );
    renderRoute('/');

    expect(await screen.findByRole('status')).toHaveTextContent('Loading…');
  });

  it('shows an empty state when the user has no apps', async () => {
    server.use(getMe(alice), getHome({ ...home, apps: [] }));
    renderRoute('/');

    expect(
      await screen.findByText('There are no applications available for you yet.'),
    ).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: 'Applications' })).not.toBeInTheDocument();
  });

  it('shows an error with a retry that loads the apps again', async () => {
    let attempts = 0;
    server.use(
      getMe(alice),
      getHome(() => {
        attempts += 1;
        return attempts === 1 ? problem(500) : HttpResponse.json(home);
      }),
    );
    const { user } = renderRoute('/');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Your applications could not be loaded.',
    );
    await user.click(screen.getByRole('button', { name: 'Retry' }));

    expect(await screen.findByRole('link', { name: 'Public' })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('shows the error state when the user cannot be loaded', async () => {
    server.use(
      getMe(() => problem(500)),
      getHome(home),
    );
    renderRoute('/');

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Your applications could not be loaded.',
    );
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    server.use(getMe(alice), getHome({ ...home, welcomeMessage: '' }));
    renderRoute('/');

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('¡Hola, Alice!');
    expect(screen.getByRole('button', { name: 'Menú de usuario' })).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: 'Jellyfin (se abre en una pestaña nueva)' }),
    ).toBeInTheDocument();
  });
});
