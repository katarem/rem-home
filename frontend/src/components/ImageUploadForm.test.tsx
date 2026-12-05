import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import type { ActionState } from '@/lib/actionState';
import { idleAction } from '@/lib/actionState';

import { ImageUploadForm } from './ImageUploadForm';

const MAX_BYTES = 1024;

function renderForm(state: ActionState = idleAction) {
  const onUpload = vi.fn();
  render(
    <ImageUploadForm
      id="upload"
      label="Image"
      hint="Up to 1 KB."
      accept="image/png"
      maxBytes={MAX_BYTES}
      tooLargeMessage="Too large."
      submitLabel="Upload"
      successMessage="Uploaded."
      state={state}
      onUpload={onUpload}
    />,
  );
  return { onUpload };
}

describe('ImageUploadForm', () => {
  it('uploads the chosen image', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderForm();
    const file = new File(['png'], 'icon.png', { type: 'image/png' });

    await user.upload(screen.getByLabelText('Image'), file);
    await user.click(screen.getByRole('button', { name: 'Upload' }));

    expect(onUpload).toHaveBeenCalledExactlyOnceWith(file);
  });

  it('asks for a file before uploading', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderForm();

    await user.click(screen.getByRole('button', { name: 'Upload' }));

    expect(screen.getByLabelText('Image')).toHaveAccessibleDescription(
      'Up to 1 KB. Choose a file first.',
    );
    expect(onUpload).not.toHaveBeenCalled();
  });

  it('rejects files over the size limit without uploading them', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderForm();

    await user.upload(
      screen.getByLabelText('Image'),
      new File(['x'.repeat(MAX_BYTES + 1)], 'big.png', { type: 'image/png' }),
    );
    await user.click(screen.getByRole('button', { name: 'Upload' }));

    expect(screen.getByLabelText('Image')).toBeInvalid();
    expect(screen.getByText('Too large.')).toBeInTheDocument();
    expect(onUpload).not.toHaveBeenCalled();
  });

  it('disables the button while uploading', () => {
    renderForm({ status: 'pending' });

    expect(screen.getByRole('button', { name: 'Uploading…' })).toBeDisabled();
  });

  it('reports the server outcome', () => {
    renderForm({ status: 'error', reason: 'unsupportedType' });

    expect(screen.getByRole('alert')).toHaveTextContent('This file type is not supported.');
  });
});
