import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import type { ActionState } from '@/lib/actionState';
import { idleAction } from '@/lib/actionState';

import { WallpaperForm } from './WallpaperForm';

function renderForm({
  wallpaperUrl = null,
  uploadState = idleAction,
  removeState = idleAction,
}: { wallpaperUrl?: string | null; uploadState?: ActionState; removeState?: ActionState } = {}) {
  const onUpload = vi.fn();
  const onRemove = vi.fn();
  render(
    <WallpaperForm
      wallpaperUrl={wallpaperUrl}
      uploadState={uploadState}
      removeState={removeState}
      onUpload={onUpload}
      onRemove={onRemove}
    />,
  );
  return { onUpload, onRemove };
}

describe('WallpaperForm', () => {
  it('explains that the default background is used when there is no wallpaper', () => {
    renderForm();

    expect(screen.getByText('No wallpaper: the default background is used.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Remove wallpaper' })).not.toBeInTheDocument();
  });

  it('previews the current wallpaper and removes it on demand', async () => {
    const user = userEvent.setup();
    const { onRemove } = renderForm({ wallpaperUrl: 'api/images/wall' });

    expect(screen.getByRole('img', { name: 'Current wallpaper' })).toHaveAttribute(
      'src',
      'api/images/wall',
    );
    await user.click(screen.getByRole('button', { name: 'Remove wallpaper' }));

    expect(onRemove).toHaveBeenCalledOnce();
  });

  it('uploads a new wallpaper', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderForm();
    const file = new File(['jpeg'], 'mountains.jpg', { type: 'image/jpeg' });

    await user.upload(screen.getByLabelText('Upload an image'), file);
    await user.click(screen.getByRole('button', { name: 'Upload wallpaper' }));

    expect(onUpload).toHaveBeenCalledExactlyOnceWith(file);
  });

  it('rejects wallpapers over 10 MB before uploading', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderForm();
    const file = new File(['jpeg'], 'huge.jpg', { type: 'image/jpeg' });
    Object.defineProperty(file, 'size', { value: 10 * 1024 * 1024 + 1 });

    await user.upload(screen.getByLabelText('Upload an image'), file);
    await user.click(screen.getByRole('button', { name: 'Upload wallpaper' }));

    expect(screen.getByText('The image is larger than 10 MB.')).toBeInTheDocument();
    expect(onUpload).not.toHaveBeenCalled();
  });

  it('confirms the removal', () => {
    renderForm({ removeState: { status: 'success' } });

    expect(screen.getByRole('status')).toHaveTextContent('Wallpaper removed.');
  });
});
