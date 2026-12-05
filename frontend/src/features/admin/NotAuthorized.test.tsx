import { screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { renderWithRouter } from '@/test/renderWithRouter';

import { NotAuthorized } from './NotAuthorized';

describe('NotAuthorized', () => {
  it('explains the missing permission and links back to the launcher', () => {
    renderWithRouter(<NotAuthorized />, '/admin');

    expect(screen.getByRole('heading', { level: 1, name: 'Not authorized' })).toBeInTheDocument();
    expect(
      screen.getByText('You do not have permission to access the administration area.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Back to home' })).toHaveAttribute('href', '/');
  });
});
