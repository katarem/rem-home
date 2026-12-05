import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { i18n } from '@/i18n';
import type { ActionState } from '@/lib/actionState';
import { idleAction } from '@/lib/actionState';
import { renderWithRouter } from '@/test/renderWithRouter';

import type { Me } from './sessionTypes';
import { UserMenu } from './UserMenu';

type MenuUser = Pick<Me, 'displayName' | 'admin' | 'accountUrl'>;

const alice: MenuUser = { displayName: 'Alice', admin: false, accountUrl: null };

function renderMenu(user: MenuUser = alice, logoutState: ActionState = idleAction) {
  const onLogout = vi.fn();
  renderWithRouter(<UserMenu user={user} logoutState={logoutState} onLogout={onLogout} />);
  return { onLogout };
}

describe('UserMenu', () => {
  it('shows who is signed in and logs out on demand', async () => {
    const user = userEvent.setup();
    const { onLogout } = renderMenu();

    expect(screen.getByRole('navigation', { name: 'User menu' })).toHaveTextContent(
      'Signed in as Alice',
    );
    await user.click(screen.getByRole('button', { name: 'Log out' }));

    expect(onLogout).toHaveBeenCalledOnce();
  });

  it('hides the account and administration links when they do not apply', () => {
    renderMenu();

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

  it('disables logout while it is in progress', () => {
    renderMenu(alice, { status: 'pending' });

    expect(screen.getByRole('button', { name: 'Logging out…' })).toBeDisabled();
  });

  it('alerts when logout fails', () => {
    renderMenu(alice, { status: 'error', reason: 'unknown' });

    expect(screen.getByRole('alert')).toHaveTextContent(
      'You could not be logged out. Please try again.',
    );
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    renderMenu({ ...alice, accountUrl: 'https://auth.example.com/settings' });

    expect(screen.getByRole('button', { name: 'Cerrar sesión' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Cuenta' })).toBeInTheDocument();
  });
});
