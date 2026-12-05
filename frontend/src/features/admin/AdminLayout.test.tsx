import { screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';
import { renderWithRouter } from '@/test/renderWithRouter';

import { AdminLayout } from './AdminLayout';

describe('AdminLayout', () => {
  it('renders the section navigation, marking the current section', () => {
    renderWithRouter(
      <AdminLayout>
        <h1>Apps page</h1>
      </AdminLayout>,
      '/admin/settings',
    );

    const nav = screen.getByRole('navigation', { name: 'Administration sections' });
    expect(within(nav).getByRole('link', { name: 'Applications' })).toHaveAttribute(
      'href',
      '/admin/apps',
    );
    expect(within(nav).getByRole('link', { name: 'Settings' })).toHaveAttribute(
      'aria-current',
      'page',
    );
    expect(within(nav).getByRole('link', { name: 'Applications' })).not.toHaveAttribute(
      'aria-current',
    );
  });

  it('renders the page inside the main landmark with a link back to the launcher', () => {
    renderWithRouter(
      <AdminLayout>
        <h1>Apps page</h1>
      </AdminLayout>,
      '/admin/apps',
    );

    expect(screen.getByRole('main')).toContainElement(
      screen.getByRole('heading', { name: 'Apps page' }),
    );
    expect(screen.getByRole('link', { name: 'Back to home' })).toHaveAttribute('href', '/');
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    renderWithRouter(<AdminLayout>{null}</AdminLayout>, '/admin/apps');

    expect(screen.getByRole('link', { name: 'Ajustes' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver al inicio' })).toBeInTheDocument();
  });
});
