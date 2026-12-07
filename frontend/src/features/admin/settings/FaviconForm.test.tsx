import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { i18n } from '@/i18n';
import type { ActionState } from '@/lib/actionState';
import { idleAction } from '@/lib/actionState';

import { FaviconForm } from './FaviconForm';

function renderForm({
  faviconUrl = null,
  uploadState = idleAction,
  removeState = idleAction,
}: { faviconUrl?: string | null; uploadState?: ActionState; removeState?: ActionState } = {}) {
  const onUpload = vi.fn();
  const onRemove = vi.fn();
  render(
    <FaviconForm
      faviconUrl={faviconUrl}
      uploadState={uploadState}
      removeState={removeState}
      onUpload={onUpload}
      onRemove={onRemove}
    />,
  );
  return { onUpload, onRemove };
}

describe('FaviconForm', () => {
  it('explains that the tab has no icon when there is no favicon', () => {
    renderForm();

    expect(screen.getByText('No favicon: browsers show their default icon.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Remove favicon' })).not.toBeInTheDocument();
  });

  it('previews the current favicon and removes it on demand', async () => {
    const user = userEvent.setup();
    const { onRemove } = renderForm({ faviconUrl: 'api/images/fav' });

    expect(screen.getByRole('img', { name: 'Current favicon' })).toHaveAttribute(
      'src',
      'api/images/fav',
    );
    await user.click(screen.getByRole('button', { name: 'Remove favicon' }));

    expect(onRemove).toHaveBeenCalledOnce();
  });

  it('uploads a new favicon', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderForm();
    const file = new File(['ico'], 'favicon.ico', { type: 'image/x-icon' });

    await user.upload(screen.getByLabelText('Upload a favicon image'), file);
    await user.click(screen.getByRole('button', { name: 'Upload favicon' }));

    expect(onUpload).toHaveBeenCalledExactlyOnceWith(file);
  });

  it('accepts ICO files in the file picker', () => {
    renderForm();

    expect(screen.getByLabelText('Upload a favicon image')).toHaveAttribute(
      'accept',
      expect.stringContaining('.ico'),
    );
  });

  it('rejects favicons over 1 MB before uploading', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderForm();
    const file = new File(['png'], 'huge.png', { type: 'image/png' });
    Object.defineProperty(file, 'size', { value: 1024 * 1024 + 1 });

    await user.upload(screen.getByLabelText('Upload a favicon image'), file);
    await user.click(screen.getByRole('button', { name: 'Upload favicon' }));

    expect(screen.getByText('The image is larger than 1 MB.')).toBeInTheDocument();
    expect(onUpload).not.toHaveBeenCalled();
  });

  it('confirms the removal', () => {
    renderForm({ removeState: { status: 'success' } });

    expect(screen.getByRole('status')).toHaveTextContent('Favicon removed.');
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    renderForm({ faviconUrl: 'api/images/fav' });

    expect(screen.getByRole('img', { name: 'Favicon actual' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Quitar favicon' })).toBeInTheDocument();
  });
});
