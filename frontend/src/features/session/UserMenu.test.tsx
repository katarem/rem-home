import { fireEvent, screen, within } from '@testing-library/react';
import { delay, http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';
import { alice, problem } from '@/test/api';
import { renderWithProviders, setCsrfCookie, stubLocationAssign } from '@/test/render';
import { server } from '@/test/server';

import type { Me } from './sessionTypes';
import { UserMenu } from './UserMenu';

const LOGOUT_URL = 'https://auth.example.com/logout?rd=https%3A%2F%2Fhome.example.com%2F';

type MenuUser = Pick<Me, 'displayName' | 'email' | 'admin' | 'accountUrl' | 'avatarUrl'>;

function renderMenu(user: MenuUser = alice) {
  return renderWithProviders(<UserMenu user={user} />);
}

function trigger(): HTMLElement {
  return screen.getByRole('button', { name: 'User menu' });
}

// The picture is decorative (`alt=""`), so it has no accessible role or name to query it by.
function queryAvatarPicture(): HTMLImageElement | null {
  return trigger().querySelector('img');
}

function getAvatarPicture(): HTMLImageElement {
  const picture = queryAvatarPicture();
  if (picture === null) {
    throw new Error('The avatar button shows no picture');
  }
  return picture;
}

async function openMenu(user: MenuUser = alice) {
  const result = renderMenu(user);
  await result.user.click(trigger());
  return { ...result, menu: screen.getByRole('menu') };
}

describe('UserMenu', () => {
  it.each([
    ['Alice', 'A'],
    ['Ada Lovelace', 'AL'],
  ])('shows the initials of %s on the avatar button', (displayName, initials) => {
    renderMenu({ ...alice, displayName });

    expect(trigger()).toHaveTextContent(initials);
    expect(trigger()).toHaveAttribute('title', `Signed in as ${displayName}`);
  });

  it('shows a user icon when the name has no letters to show', () => {
    renderMenu({ ...alice, displayName: '' });

    expect(trigger()).toHaveTextContent('');
    expect(trigger().querySelector('svg')).not.toBeNull();
  });

  it('shows the user picture instead of the initials when there is one', () => {
    renderMenu({ ...alice, avatarUrl: 'api/images/abc' });

    expect(getAvatarPicture()).toHaveAttribute('src', 'api/images/abc');
    expect(getAvatarPicture()).toHaveAttribute('alt', '');
    expect(trigger()).not.toHaveTextContent('A');
    expect(trigger()).toHaveAccessibleName('User menu');
    expect(trigger()).toHaveAttribute('title', 'Signed in as Alice');
  });

  it('falls back to the initials when the user picture cannot be loaded', () => {
    renderMenu({ ...alice, avatarUrl: 'api/images/abc' });

    fireEvent.error(getAvatarPicture());

    expect(queryAvatarPicture()).toBeNull();
    expect(trigger()).toHaveTextContent('A');
    expect(trigger()).toHaveAccessibleName('User menu');
    expect(trigger()).toHaveAttribute('title', 'Signed in as Alice');
  });

  it('shows the initials when the user has no picture', () => {
    renderMenu({ ...alice, avatarUrl: null });

    expect(queryAvatarPicture()).toBeNull();
    expect(trigger()).toHaveTextContent('A');
    expect(trigger()).toHaveAccessibleName('User menu');
    expect(trigger()).toHaveAttribute('title', 'Signed in as Alice');
  });

  it('replaces the old row of links with a closed menu', () => {
    renderMenu({ ...alice, admin: true, accountUrl: 'https://auth.example.com/settings' });

    expect(screen.queryByRole('navigation', { name: 'User menu' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Log out' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
    expect(screen.queryByRole('menu')).not.toBeInTheDocument();
  });

  it('shows who is signed in, Settings and Log out, without the links that do not apply', async () => {
    const { menu } = await openMenu();

    expect(menu).toHaveTextContent('Alice');
    expect(menu).toHaveTextContent('alice@example.com');
    expect(within(menu).getByRole('menuitem', { name: 'Settings' })).toBeInTheDocument();
    expect(within(menu).getByRole('menuitem', { name: 'Log out' })).toBeInTheDocument();
    expect(
      within(menu).queryByRole('menuitem', { name: 'Administration' }),
    ).not.toBeInTheDocument();
    expect(within(menu).queryByRole('menuitem', { name: 'Account' })).not.toBeInTheDocument();
  });

  it('links administrators to the administration area', async () => {
    const { menu } = await openMenu({ ...alice, admin: true });

    expect(within(menu).getByRole('menuitem', { name: 'Administration' })).toHaveAttribute(
      'href',
      '/admin',
    );
  });

  it('links to the identity provider account page when configured', async () => {
    const { menu } = await openMenu({ ...alice, accountUrl: 'https://auth.example.com/settings' });

    expect(within(menu).getByRole('menuitem', { name: 'Account' })).toHaveAttribute(
      'href',
      'https://auth.example.com/settings',
    );
  });

  it.each(['{Enter}', '{ArrowDown}'])('opens with the keyboard (%s)', async (key) => {
    const { user } = renderMenu();

    trigger().focus();
    await user.keyboard(key);

    expect(screen.getByRole('menu')).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: 'Settings' })).toHaveFocus();
  });

  it('logs out with the CSRF token and goes to the redirect URL returned by the server', async () => {
    const assign = stubLocationAssign();
    setCsrfCookie('csrf-123');
    let csrfHeader: string | null = null;
    server.use(
      http.post('*/logout', ({ request }) => {
        csrfHeader = request.headers.get('X-XSRF-TOKEN');
        return HttpResponse.json({ redirectUrl: LOGOUT_URL });
      }),
    );
    const { user, menu } = await openMenu();

    await user.click(within(menu).getByRole('menuitem', { name: 'Log out' }));

    await expect.poll(() => assign.mock.calls).toEqual([[LOGOUT_URL]]);
    expect(csrfHeader).toBe('csrf-123');
    // The browser is leaving the app: the pending state stays meanwhile.
    expect(screen.getByRole('status')).toHaveTextContent('Logging out…');
  });

  it('shows the progress, keeps the focus on the avatar and disables logout while logging out', async () => {
    stubLocationAssign();
    server.use(
      http.post('*/logout', async () => {
        await delay('infinite');
        return HttpResponse.json({ redirectUrl: LOGOUT_URL });
      }),
    );
    const { user, menu } = await openMenu();

    await user.click(within(menu).getByRole('menuitem', { name: 'Log out' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Logging out…');
    expect(screen.queryByRole('menu')).not.toBeInTheDocument();
    expect(trigger()).toHaveFocus();

    await user.keyboard('{Enter}');

    expect(await screen.findByRole('menuitem', { name: 'Log out' })).toHaveAttribute(
      'aria-disabled',
      'true',
    );
  });

  it('alerts and stays on the page when logout fails', async () => {
    const assign = stubLocationAssign();
    server.use(http.post('*/logout', () => problem(500)));
    const { user, menu } = await openMenu();

    await user.click(within(menu).getByRole('menuitem', { name: 'Log out' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'You could not be logged out. Please try again.',
    );
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    await user.click(trigger());
    expect(await screen.findByRole('menuitem', { name: 'Log out' })).not.toHaveAttribute(
      'aria-disabled',
    );
    expect(assign).not.toHaveBeenCalled();
  });

  it('opens the preferences dialog from Settings and gives the focus back to the avatar', async () => {
    const { user, menu } = await openMenu();

    await user.click(within(menu).getByRole('menuitem', { name: 'Settings' }));

    expect(await screen.findByRole('dialog', { name: 'Settings' })).toBeInTheDocument();
    expect(screen.queryByRole('menu')).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Close' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(trigger()).toHaveFocus();
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    const { user } = renderMenu({
      ...alice,
      admin: true,
      accountUrl: 'https://auth.example.com/settings',
    });

    await user.click(screen.getByRole('button', { name: 'Menú de usuario' }));

    const menu = screen.getByRole('menu');
    expect(within(menu).getByRole('menuitem', { name: 'Configuración' })).toBeInTheDocument();
    expect(within(menu).getByRole('menuitem', { name: 'Administración' })).toBeInTheDocument();
    expect(within(menu).getByRole('menuitem', { name: 'Cuenta' })).toBeInTheDocument();
    expect(within(menu).getByRole('menuitem', { name: 'Cerrar sesión' })).toBeInTheDocument();
  });
});
