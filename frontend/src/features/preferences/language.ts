import type { i18n as I18n } from 'i18next';

import { supportedLanguages, type SupportedLanguage } from '@/locales/resources';

import { readPreference, writePreference } from './preferenceStorage';

/** Read by the i18next language detector (see `src/i18n.ts`) before the browser languages. */
export const LANGUAGE_STORAGE_KEY = 'rem-home.language';

export type LanguagePreference = 'system' | SupportedLanguage;

function isSupportedLanguage(value: string | null): value is SupportedLanguage {
  return supportedLanguages.some((language) => language === value);
}

export function readLanguagePreference(): LanguagePreference {
  const stored = readPreference(LANGUAGE_STORAGE_KEY);
  return isSupportedLanguage(stored) ? stored : 'system';
}

/**
 * Switches the UI language now and remembers the choice in this browser. "system" forgets it and
 * detects the language again, which then comes from the browser preferences.
 */
export async function changeLanguagePreference(
  i18n: I18n,
  preference: LanguagePreference,
): Promise<void> {
  if (preference === 'system') {
    writePreference(LANGUAGE_STORAGE_KEY, null);
    await i18n.changeLanguage();
    return;
  }
  writePreference(LANGUAGE_STORAGE_KEY, preference);
  await i18n.changeLanguage(preference);
}
