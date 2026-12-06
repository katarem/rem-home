import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { i18n } from '@/i18n';
import type { ActionState } from '@/lib/actionState';
import { idleAction } from '@/lib/actionState';

import type { AdminApp } from './adminAppTypes';
import { AppForm } from './AppForm';

const existingApp: AdminApp = {
  id: '0193a1b2-0000-7000-8000-000000000001',
  name: 'Jellyfin',
  url: 'https://jellyfin.example.com',
  description: 'Movies',
  requiredGroups: ['jellyfin_user'],
  sortOrder: 2,
  openInNewTab: true,
  icon: { mode: 'UPLOAD', ref: null, imageUrl: 'api/images/abc', updatedAt: null },
};

function renderForm({ app, state = idleAction }: { app?: AdminApp; state?: ActionState } = {}) {
  const onSubmit = vi.fn();
  const onCancel = vi.fn();
  render(<AppForm app={app} submitState={state} onSubmit={onSubmit} onCancel={onCancel} />);
  return { onSubmit, onCancel };
}

async function fillRequiredFields(user: ReturnType<typeof userEvent.setup>) {
  await user.type(screen.getByLabelText('Name'), 'Jellyfin');
  await user.type(screen.getByLabelText('URL'), 'https://jellyfin.example.com');
}

describe('AppForm', () => {
  it('leaves "Open in new tab" unchecked by default and submits openInNewTab: false', async () => {
    const user = userEvent.setup();
    const { onSubmit } = renderForm();

    expect(screen.getByRole('checkbox', { name: 'Open in new tab' })).not.toBeChecked();
    await fillRequiredFields(user);
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(onSubmit).toHaveBeenCalledExactlyOnceWith({
      name: 'Jellyfin',
      url: 'https://jellyfin.example.com',
      description: '',
      requiredGroups: [],
      sortOrder: 0,
      openInNewTab: false,
      iconMode: 'AUTO',
      iconRef: null,
    });
  });

  it('submits openInNewTab: true when "Open in new tab" is checked', async () => {
    const user = userEvent.setup();
    const { onSubmit } = renderForm();

    await fillRequiredFields(user);
    await user.click(screen.getByRole('checkbox', { name: 'Open in new tab' }));
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(onSubmit).toHaveBeenCalledExactlyOnceWith(
      expect.objectContaining({ openInNewTab: true }),
    );
  });

  it('shows translated validation errors next to the fields and does not submit', async () => {
    const user = userEvent.setup();
    const { onSubmit } = renderForm();

    await user.type(screen.getByLabelText('URL'), 'jellyfin.local');
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(screen.getByLabelText('Name')).toBeInvalid();
    expect(screen.getByLabelText('Name')).toHaveAccessibleDescription('Enter a name.');
    expect(screen.getByLabelText('URL')).toHaveAccessibleDescription(
      'Full address, starting with http:// or https://. Enter a full URL starting with http:// or https://.',
    );
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('asks for the dashboard-icons name only when that icon source is selected', async () => {
    const user = userEvent.setup();
    const { onSubmit } = renderForm();

    expect(screen.queryByLabelText('dashboard-icons name')).not.toBeInTheDocument();
    await fillRequiredFields(user);
    await user.selectOptions(screen.getByLabelText('Icon source'), 'DASHBOARD_ICON');
    await user.type(screen.getByLabelText('dashboard-icons name'), 'jellyfin');
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(onSubmit).toHaveBeenCalledExactlyOnceWith(
      expect.objectContaining({ iconMode: 'DASHBOARD_ICON', iconRef: 'jellyfin' }),
    );
  });

  it('validates the image URL icon source', async () => {
    const user = userEvent.setup();
    const { onSubmit } = renderForm();

    await fillRequiredFields(user);
    await user.selectOptions(screen.getByLabelText('Icon source'), 'URL');
    await user.type(screen.getByLabelText('Image URL'), 'not a url');
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(screen.getByLabelText('Image URL')).toBeInvalid();
    expect(
      screen.getByText('Enter a full image URL starting with http:// or https://.'),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('only offers keeping an uploaded image for apps that already have one', () => {
    renderForm();

    const options = within(screen.getByLabelText('Icon source')).getAllByRole('option');
    expect(options.map((option) => option.getAttribute('value'))).toEqual([
      'AUTO',
      'DASHBOARD_ICON',
      'URL',
    ]);
  });

  it('prefills the values of the app being edited', async () => {
    const user = userEvent.setup();
    const { onSubmit } = renderForm({ app: existingApp });

    expect(screen.getByLabelText('Name')).toHaveValue('Jellyfin');
    expect(screen.getByLabelText('Required groups')).toHaveValue('jellyfin_user');
    expect(screen.getByLabelText('Sort order')).toHaveValue(2);
    expect(screen.getByRole('checkbox', { name: 'Open in new tab' })).toBeChecked();
    expect(screen.getByLabelText('Icon source')).toHaveValue('UPLOAD');
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(onSubmit).toHaveBeenCalledExactlyOnceWith({
      name: 'Jellyfin',
      url: 'https://jellyfin.example.com',
      description: 'Movies',
      requiredGroups: ['jellyfin_user'],
      sortOrder: 2,
      openInNewTab: true,
      iconMode: 'UPLOAD',
      iconRef: null,
    });
  });

  it('cancels on demand', async () => {
    const user = userEvent.setup();
    const { onCancel } = renderForm();

    await user.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(onCancel).toHaveBeenCalledOnce();
  });

  it('disables saving while the request is pending', () => {
    renderForm({ state: { status: 'pending' } });
    expect(screen.getByRole('button', { name: 'Saving…' })).toBeDisabled();
  });

  it('alerts when the server could not save the app', () => {
    renderForm({ state: { status: 'error', reason: 'unknown' } });

    expect(screen.getByRole('alert')).toHaveTextContent('Something went wrong. Please try again.');
  });

  it('labels the new tab checkbox in Spanish', async () => {
    await i18n.changeLanguage('es');
    renderForm();

    expect(screen.getByRole('checkbox', { name: 'Abrir en una pestaña nueva' })).not.toBeChecked();
  });
});
