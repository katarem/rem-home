import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import type { ActionState } from '@/lib/actionState';
import { idleAction } from '@/lib/actionState';

import type { AdminAppIcon } from './adminAppTypes';
import { IconSettings } from './IconSettings';

const autoIcon: AdminAppIcon = {
  mode: 'AUTO',
  ref: null,
  imageUrl: 'api/images/abc',
  updatedAt: '2026-12-05T10:15:00Z',
};

function renderSettings({
  icon = autoIcon,
  uploadState = idleAction,
  refreshState = idleAction,
}: { icon?: AdminAppIcon; uploadState?: ActionState; refreshState?: ActionState } = {}) {
  const onUpload = vi.fn();
  const onRefresh = vi.fn();
  render(
    <IconSettings
      appName="Jellyfin"
      icon={icon}
      uploadState={uploadState}
      refreshState={refreshState}
      onUpload={onUpload}
      onRefresh={onRefresh}
    />,
  );
  return { onUpload, onRefresh };
}

describe('IconSettings', () => {
  it('describes the current icon source', () => {
    renderSettings({ icon: { ...autoIcon, mode: 'DASHBOARD_ICON', ref: 'jellyfin' } });

    expect(screen.getByText('dashboard-icons: jellyfin')).toBeInTheDocument();
    expect(screen.getByText(/^Updated /)).toBeInTheDocument();
  });

  it('explains that there is no icon yet', () => {
    renderSettings({ icon: { ...autoIcon, imageUrl: null, updatedAt: null } });

    expect(screen.getByText('No icon yet: the app initial is shown instead.')).toBeInTheDocument();
  });

  it('uploads a replacement icon', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderSettings();
    const file = new File(['png'], 'jellyfin.png', { type: 'image/png' });

    await user.upload(screen.getByLabelText('Upload an image'), file);
    await user.click(screen.getByRole('button', { name: 'Upload icon' }));

    expect(onUpload).toHaveBeenCalledExactlyOnceWith(file);
  });

  it('rejects icons over 1 MB before uploading', async () => {
    const user = userEvent.setup();
    const { onUpload } = renderSettings();

    await user.upload(
      screen.getByLabelText('Upload an image'),
      new File([new Uint8Array(1024 * 1024 + 1)], 'huge.png', { type: 'image/png' }),
    );
    await user.click(screen.getByRole('button', { name: 'Upload icon' }));

    expect(screen.getByText('The image is larger than 1 MB.')).toBeInTheDocument();
    expect(onUpload).not.toHaveBeenCalled();
  });

  it('reports a server rejection of the uploaded file', () => {
    renderSettings({ uploadState: { status: 'error', reason: 'tooLarge' } });

    expect(screen.getByRole('alert')).toHaveTextContent('The image is larger than 1 MB.');
  });

  it('refreshes the icon from its source', async () => {
    const user = userEvent.setup();
    const { onRefresh } = renderSettings();

    await user.click(screen.getByRole('button', { name: 'Refresh icon' }));

    expect(onRefresh).toHaveBeenCalledOnce();
  });

  it('confirms that the refresh was requested', () => {
    renderSettings({ refreshState: { status: 'success' } });

    expect(screen.getByRole('status')).toHaveTextContent('Icon refresh requested.');
  });

  it('does not allow refreshing an uploaded icon', () => {
    renderSettings({ icon: { ...autoIcon, mode: 'UPLOAD' } });

    const refresh = screen.getByRole('button', { name: 'Refresh icon' });
    expect(refresh).toBeDisabled();
    expect(refresh).toHaveAccessibleDescription(
      'Uploaded icons cannot be refreshed. Choose another icon source to fetch it again.',
    );
  });
});
