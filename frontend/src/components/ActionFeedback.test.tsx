import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { ActionFeedback } from './ActionFeedback';

describe('ActionFeedback', () => {
  it('renders nothing while idle or pending', () => {
    const { container, rerender } = render(
      <ActionFeedback state={{ status: 'idle' }} successMessage="Saved." />,
    );
    expect(container).toBeEmptyDOMElement();

    rerender(<ActionFeedback state={{ status: 'pending' }} successMessage="Saved." />);
    expect(container).toBeEmptyDOMElement();
  });

  it('announces success politely', () => {
    render(<ActionFeedback state={{ status: 'success' }} successMessage="Saved." />);

    expect(screen.getByRole('status')).toHaveTextContent('Saved.');
  });

  it.each([
    ['tooLarge', 'Over 1 MB.'],
    ['unsupportedType', 'This file type is not supported.'],
    ['unknown', 'Something went wrong. Please try again.'],
  ] as const)('explains a "%s" error', (reason, message) => {
    render(
      <ActionFeedback
        state={{ status: 'error', reason }}
        successMessage="Saved."
        tooLargeMessage="Over 1 MB."
      />,
    );

    expect(screen.getByRole('alert')).toHaveTextContent(message);
  });
});
