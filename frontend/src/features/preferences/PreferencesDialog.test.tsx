import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { UserMenu } from '@/features/session/UserMenu';
import { i18n } from '@/i18n';
import { alice } from '@/test/api';
import { stubColorScheme } from '@/test/colorScheme';
import { renderWithProviders } from '@/test/render';

import { LANGUAGE_STORAGE_KEY } from './language';
import { PreferencesDialog } from './PreferencesDialog';
import { THEME_STORAGE_KEY } from './theme';

function renderDialog() {
  const user = userEvent.setup();
  render(<PreferencesDialog open onOpenChange={vi.fn()} />);
  return { user, dialog: screen.getByRole('dialog', { name: 'Settings' }) };
}

function preferBrowserLanguages(languages: readonly string[]): void {
  vi.spyOn(navigator, 'languages', 'get').mockReturnValue(languages);
  vi.spyOn(navigator, 'language', 'get').mockReturnValue(languages[0] ?? '');
}

describe('PreferencesDialog', () => {
  it('starts from "System" for both preferences when nothing was chosen', () => {
    renderDialog();

    expect(screen.getByLabelText('Theme')).toHaveDisplayValue('System');
    expect(screen.getByLabelText('Language')).toHaveDisplayValue('System');
    expect(screen.queryByRole('button', { name: 'Save' })).not.toBeInTheDocument();
  });

  it('applies and stores a forced theme at once', async () => {
    const { user } = renderDialog();

    await user.selectOptions(screen.getByLabelText('Theme'), 'Dark');

    expect(document.documentElement).toHaveClass('dark');
    expect(document.documentElement).not.toHaveClass('light');
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
  });

  it('follows the system theme again and forgets the choice with "System"', async () => {
    stubColorScheme('dark');
    localStorage.setItem(THEME_STORAGE_KEY, 'light');
    const { user } = renderDialog();
    expect(screen.getByLabelText('Theme')).toHaveDisplayValue('Light');

    await user.selectOptions(screen.getByLabelText('Theme'), 'System');

    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBeNull();
    expect(document.documentElement).toHaveClass('dark');
    expect(document.documentElement).not.toHaveClass('light');
  });

  it('switches the language at once and stores it', async () => {
    const { user, dialog } = renderDialog();

    await user.selectOptions(screen.getByLabelText('Language'), 'Español');

    expect(
      await within(dialog).findByRole('heading', { name: 'Configuración' }),
    ).toBeInTheDocument();
    expect(within(dialog).getByLabelText('Tema')).toBeInTheDocument();
    expect(document.documentElement).toHaveAttribute('lang', 'es');
    expect(localStorage.getItem(LANGUAGE_STORAGE_KEY)).toBe('es');
  });

  it('goes back to the browser language and forgets the choice with "System"', async () => {
    preferBrowserLanguages(['en-US']);
    localStorage.setItem(LANGUAGE_STORAGE_KEY, 'es');
    await i18n.changeLanguage('es');
    const user = userEvent.setup();
    render(<PreferencesDialog open onOpenChange={vi.fn()} />);
    expect(screen.getByLabelText('Idioma')).toHaveDisplayValue('Español');

    await user.selectOptions(screen.getByLabelText('Idioma'), 'Sistema');

    expect(await screen.findByRole('heading', { name: 'Settings' })).toBeInTheDocument();
    expect(i18n.resolvedLanguage).toBe('en');
    expect(document.documentElement).toHaveAttribute('lang', 'en');
    expect(localStorage.getItem(LANGUAGE_STORAGE_KEY)).toBeNull();
  });

  it('shows the stored choices when opened again from the user menu', async () => {
    const { user } = renderWithProviders(<UserMenu user={alice} />);
    async function openPreferences() {
      await user.click(screen.getByRole('button', { name: 'User menu' }));
      await user.click(screen.getByRole('menuitem', { name: 'Settings' }));
      return screen.findByRole('dialog', { name: 'Settings' });
    }

    await openPreferences();
    await user.selectOptions(screen.getByLabelText('Theme'), 'Dark');
    await user.click(screen.getByRole('button', { name: 'Close' }));
    await openPreferences();

    expect(screen.getByLabelText('Theme')).toHaveDisplayValue('Dark');
    expect(screen.getByLabelText('Language')).toHaveDisplayValue('System');
  });
});
