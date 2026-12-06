import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { AppIcon } from './AppIcon';

describe('AppIcon', () => {
  it('renders the icon as a decorative image', () => {
    const { container } = render(<AppIcon name="Jellyfin" src="api/images/abc" />);

    const image = container.querySelector('img');
    expect(image).toHaveAttribute('src', 'api/images/abc');
    expect(image).toHaveAttribute('alt', '');
    expect(screen.queryByRole('img')).not.toBeInTheDocument();
  });

  it('shows the app initial when there is no icon', () => {
    const { container } = render(<AppIcon name="jellyfin" src={null} />);

    expect(container.querySelector('img')).not.toBeInTheDocument();
    expect(screen.getByText('J')).toHaveAttribute('aria-hidden', 'true');
  });

  it('falls back to the app initial when the image cannot be loaded', () => {
    const { container } = render(<AppIcon name="Ops" src="api/images/missing" />);

    const image = container.querySelector('img');
    if (image === null) {
      throw new Error('Expected the icon image to be rendered');
    }
    fireEvent.error(image);

    expect(container.querySelector('img')).not.toBeInTheDocument();
    expect(screen.getByText('O')).toBeInTheDocument();
  });
});
