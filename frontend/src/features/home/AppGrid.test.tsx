import { render, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { AppGrid } from './AppGrid';
import type { HomeApp } from './homeTypes';

const apps: readonly HomeApp[] = [
  {
    id: '1',
    name: 'Public',
    url: 'https://public.example.com',
    description: '',
    openInNewTab: false,
    iconUrl: null,
  },
  {
    id: '2',
    name: 'Jellyfin',
    url: 'https://jellyfin.example.com',
    description: '',
    openInNewTab: true,
    iconUrl: null,
  },
];

describe('AppGrid', () => {
  it('lists exactly the given apps, in order', () => {
    render(<AppGrid apps={apps} />);

    const section = screen.getByRole('region', { name: 'Applications' });
    const items = within(section).getAllByRole('listitem');
    expect(items).toHaveLength(2);
    expect(within(items[0] ?? section).getByRole('link')).toHaveAccessibleName('Public');
    expect(within(items[1] ?? section).getByRole('link')).toHaveAccessibleName(
      'Jellyfin (opens in a new tab)',
    );
  });

  it('explains that there are no apps when the list is empty', () => {
    render(<AppGrid apps={[]} />);

    expect(
      screen.getByText('There are no applications available for you yet.'),
    ).toBeInTheDocument();
    expect(screen.queryByRole('list')).not.toBeInTheDocument();
  });
});
