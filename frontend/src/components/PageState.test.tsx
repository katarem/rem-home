import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { i18n } from '@/i18n';

import { PageState } from './PageState';

describe('PageState', () => {
  it('announces the loading state', () => {
    render(<PageState status="loading" />);

    expect(screen.getByRole('status')).toHaveTextContent('Loading…');
  });

  it('shows the empty message', () => {
    render(<PageState status="empty" message="No apps yet." />);

    expect(screen.getByText('No apps yet.')).toBeInTheDocument();
  });

  it('alerts about an error and retries on demand', async () => {
    const user = userEvent.setup();
    const onRetry = vi.fn();
    render(<PageState status="error" onRetry={onRetry} />);

    expect(screen.getByRole('alert')).toHaveTextContent('Something went wrong. Please try again.');
    await user.click(screen.getByRole('button', { name: 'Retry' }));

    expect(onRetry).toHaveBeenCalledOnce();
  });

  it('omits the retry button when the error cannot be retried', () => {
    render(<PageState status="error" />);

    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('uses the Spanish default texts', async () => {
    await i18n.changeLanguage('es');
    render(<PageState status="loading" />);

    expect(screen.getByRole('status')).toHaveTextContent('Cargando…');
  });
});
