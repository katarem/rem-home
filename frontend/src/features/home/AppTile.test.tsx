import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';

import { AppTile } from './AppTile';
import type { HomeApp } from './homeTypes';

function homeApp(overrides: Partial<HomeApp> = {}): HomeApp {
  return {
    id: '0193a1b2-0000-7000-8000-000000000001',
    name: 'Jellyfin',
    url: 'https://jellyfin.example.com',
    description: '',
    openInNewTab: false,
    iconUrl: 'api/images/0193a1b2-0000-7000-8000-0000000000aa',
    ...overrides,
  };
}

describe('AppTile', () => {
  it('opens the app in the same tab by default', () => {
    render(<AppTile app={homeApp()} />);

    const link = screen.getByRole('link', { name: 'Jellyfin' });
    expect(link).toHaveAttribute('href', 'https://jellyfin.example.com');
    expect(link).not.toHaveAttribute('target');
    expect(link).not.toHaveAttribute('rel');
  });

  it('opens the app in a new tab without opener access when openInNewTab is set', () => {
    render(<AppTile app={homeApp({ openInNewTab: true })} />);

    const link = screen.getByRole('link', { name: 'Jellyfin (opens in a new tab)' });
    expect(link).toHaveAttribute('target', '_blank');
    expect(link).toHaveAttribute('rel', 'noopener noreferrer');
  });

  it('announces the new tab in Spanish', async () => {
    await i18n.changeLanguage('es');
    render(<AppTile app={homeApp({ openInNewTab: true })} />);

    expect(
      screen.getByRole('link', { name: 'Jellyfin (se abre en una pestaña nueva)' }),
    ).toBeInTheDocument();
  });

  it('exposes the description as the accessible description of the link', () => {
    render(<AppTile app={homeApp({ description: 'Movies and series' })} />);

    const link = screen.getByRole('link', { name: 'Jellyfin' });
    expect(link).toHaveAccessibleDescription('Movies and series');
    expect(link).toHaveAttribute('title', 'Movies and series');
  });

  it('shows the app initial when the app has no icon yet', () => {
    render(<AppTile app={homeApp({ iconUrl: null })} />);

    expect(screen.getByText('J')).toBeInTheDocument();
  });
});
