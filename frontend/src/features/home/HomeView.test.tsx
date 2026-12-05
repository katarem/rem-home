import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import type { Home } from './homeTypes';
import { HomeView } from './HomeView';

const home: Home = {
  welcomeMessage: 'Welcome home, {name}',
  wallpaperUrl: 'api/images/0193a1b2-0000-7000-8000-0000000000ff',
  apps: [
    {
      id: '1',
      name: 'Public',
      url: 'https://public.example.com',
      description: '',
      openInNewTab: false,
      iconUrl: null,
    },
  ],
};

const userMenu = <button type="button">Menu</button>;

describe('HomeView', () => {
  it('shows the welcome message, the apps, the user menu and the wallpaper', () => {
    const { container } = render(
      <HomeView content={{ status: 'ready', home }} displayName="Alice" userMenu={userMenu} />,
    );

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Welcome home, Alice');
    expect(screen.getByRole('link', { name: 'Public' })).toBeInTheDocument();
    expect(screen.getByRole('banner')).toContainElement(
      screen.getByRole('button', { name: 'Menu' }),
    );
    expect(container.firstElementChild).toHaveAttribute(
      'style',
      'background-image: url("api/images/0193a1b2-0000-7000-8000-0000000000ff");',
    );
  });

  it('uses the default background when there is no wallpaper', () => {
    const { container } = render(
      <HomeView
        content={{ status: 'ready', home: { ...home, wallpaperUrl: null } }}
        displayName="Alice"
        userMenu={userMenu}
      />,
    );

    expect(container.firstElementChild?.getAttribute('style')).toBeNull();
  });

  it('shows the empty state when the user has no apps', () => {
    render(
      <HomeView
        content={{ status: 'ready', home: { ...home, apps: [] } }}
        displayName="Alice"
        userMenu={userMenu}
      />,
    );

    expect(
      screen.getByText('There are no applications available for you yet.'),
    ).toBeInTheDocument();
  });

  it('shows the loading state with the user menu still available', () => {
    render(<HomeView content={{ status: 'loading' }} displayName="Alice" userMenu={userMenu} />);

    expect(screen.getByRole('status')).toHaveTextContent('Loading…');
    expect(screen.getByRole('button', { name: 'Menu' })).toBeInTheDocument();
  });

  it('shows the error state and retries', async () => {
    const user = userEvent.setup();
    const onRetry = vi.fn();
    render(
      <HomeView content={{ status: 'error', onRetry }} displayName="Alice" userMenu={userMenu} />,
    );

    expect(screen.getByRole('alert')).toHaveTextContent('Your applications could not be loaded.');
    await user.click(screen.getByRole('button', { name: 'Retry' }));

    expect(onRetry).toHaveBeenCalledOnce();
  });
});
