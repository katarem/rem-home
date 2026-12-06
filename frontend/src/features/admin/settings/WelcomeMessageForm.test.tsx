import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import type { ActionState } from '@/lib/actionState';
import { idleAction } from '@/lib/actionState';

import { WelcomeMessageForm } from './WelcomeMessageForm';

function renderForm(welcomeMessage = '', saveState: ActionState = idleAction) {
  const onSave = vi.fn();
  render(
    <WelcomeMessageForm welcomeMessage={welcomeMessage} saveState={saveState} onSave={onSave} />,
  );
  return { onSave };
}

describe('WelcomeMessageForm', () => {
  it('saves the edited message', async () => {
    const user = userEvent.setup();
    const { onSave } = renderForm('Hello');

    const field = screen.getByLabelText('Message');
    expect(field).toHaveValue('Hello');
    await user.clear(field);
    await user.type(field, 'Welcome back, {{name}');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect(onSave).toHaveBeenCalledExactlyOnceWith('Welcome back, {name}');
  });

  it('allows an empty message to restore the default greeting', async () => {
    const user = userEvent.setup();
    const { onSave } = renderForm('Hello');

    await user.clear(screen.getByLabelText('Message'));
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect(onSave).toHaveBeenCalledExactlyOnceWith('');
  });

  it('counts characters and rejects messages over 500 characters', async () => {
    const user = userEvent.setup();
    const { onSave } = renderForm();

    const field = screen.getByLabelText('Message');
    expect(screen.getByText('0 / 500 characters')).toBeInTheDocument();
    await user.click(field);
    await user.paste('x'.repeat(501));
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect(screen.getByText('501 / 500 characters')).toBeInTheDocument();
    expect(field).toBeInvalid();
    expect(field).toHaveAccessibleDescription(/Use at most 500 characters\./);
    expect(onSave).not.toHaveBeenCalled();
  });

  it('confirms the save', () => {
    renderForm('Hello', { status: 'success' });

    expect(screen.getByRole('status')).toHaveTextContent('Welcome message saved.');
  });

  it('disables saving while the request is pending', () => {
    renderForm('Hello', { status: 'pending' });

    expect(screen.getByRole('button', { name: 'Saving…' })).toBeDisabled();
  });
});
