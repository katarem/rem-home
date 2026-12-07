import { describe, expect, it, vi } from 'vitest';

import { createI18n } from '@/i18n';

import { changeLanguagePreference, LANGUAGE_STORAGE_KEY, readLanguagePreference } from './language';

function preferBrowserLanguages(languages: readonly string[]): void {
  vi.spyOn(navigator, 'languages', 'get').mockReturnValue(languages);
  vi.spyOn(navigator, 'language', 'get').mockReturnValue(languages[0] ?? '');
}

describe('language preference', () => {
  it('stores an explicit choice and switches the language at once', async () => {
    preferBrowserLanguages(['en-US']);
    const instance = createI18n();

    await changeLanguagePreference(instance, 'es');

    expect(instance.resolvedLanguage).toBe('es');
    expect(localStorage.getItem(LANGUAGE_STORAGE_KEY)).toBe('es');
    expect(readLanguagePreference()).toBe('es');
  });

  it('forgets the choice for "system" and goes back to the browser language', async () => {
    preferBrowserLanguages(['en-US']);
    localStorage.setItem(LANGUAGE_STORAGE_KEY, 'es');
    const instance = createI18n();
    expect(instance.resolvedLanguage).toBe('es');

    await changeLanguagePreference(instance, 'system');

    expect(instance.resolvedLanguage).toBe('en');
    expect(localStorage.getItem(LANGUAGE_STORAGE_KEY)).toBeNull();
    expect(readLanguagePreference()).toBe('system');
  });

  it('reads an unsupported stored language as "system"', () => {
    localStorage.setItem(LANGUAGE_STORAGE_KEY, 'fr');

    expect(readLanguagePreference()).toBe('system');
  });
});
