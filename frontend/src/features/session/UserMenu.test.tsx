import { screen } from '@testing-library/react';
import { delay, http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';
import { alice, problem } from '@/test/api';
import { renderWithProviders, setCsrfCookie, stubLocationAssign } from '@/test/render';
import { server } from '@/test/server';

import type { Me } from './sessionTypes';
import { UserMenu } from './UserMenu';

const LOGOUT_URL = 'https://auth.example.com/logout?rd=https%3A%2F%2Fhome.example.com%2F';

function renderMenu(user: Pick<Me, 'displayName' | 'admin' | 'accountUrl'> = alice) {
  return renderWithProviders(<UserMenu user={user} />);
}

describe('UserMenu', () => {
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
    const { user } = renderMenu();

    await user.click(screen.getByRole('button', { name: 'Log out' }));

    await expect.poll(() => assign.mock.calls).toEqual([[LOGOUT_URL]]);
    expect(csrfHeader).toBe('csrf-123');
    // The browser is leaving the app: the button stays in its pending state meanwhile.
    expect(screen.getByRole('button', { name: 'Logging out…' })).toBeDisabled();
  });

  it('disables logout while the request is in progress', async () => {
    stubLocationAssign();
    server.use(
      http.post('*/logout', async () => {
        await delay('infinite');
        return HttpResponse.json({ redirectUrl: LOGOUT_URL });
      }),
    );
    const { user } = renderMenu();

    await user.click(screen.getByRole('button', { name: 'Log out' }));

    expect(await screen.findByRole('button', { name: 'Logging out…' })).toBeDisabled();
  });

  it('alerts and stays on the page when logout fails', async () => {
    const assign = stubLocationAssign();
    server.use(http.post('*/logout', () => problem(500)));
    const { user } = renderMenu();

    await user.click(screen.getByRole('button', { name: 'Log out' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'You could not be logged out. Please try again.',
    );
    expect(screen.getByRole('button', { name: 'Log out' })).toBeEnabled();
    expect(assign).not.toHaveBeenCalled();
  });

  it('shows who is signed in and hides the account and administration links when they do not apply', () => {
    renderMenu();

    expect(screen.getByRole('navigation', { name: 'User menu' })).toHaveTextContent(
      'Signed in as Alice',
    );
    expect(screen.queryByRole('link', { name: 'Account' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Administration' })).not.toBeInTheDocument();
  });

  it('links to the identity provider account page when configured', () => {
    renderMenu({ ...alice, accountUrl: 'https://auth.example.com/settings' });

    expect(screen.getByRole('link', { name: 'Account' })).toHaveAttribute(
      'href',
      'https://auth.example.com/settings',
    );
  });

  it('links administrators to the administration area', () => {
    renderMenu({ ...alice, admin: true });

    expect(screen.getByRole('link', { name: 'Administration' })).toHaveAttribute('href', '/admin');
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    renderMenu({ ...alice, accountUrl: 'https://auth.example.com/settings' });

    expect(screen.getByRole('button', { name: 'Cerrar sesión' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Cuenta' })).toBeInTheDocument();
  });
});
