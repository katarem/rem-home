import { z } from 'zod';

import { readPreference, writePreference } from './preferenceStorage';

/** Must match the key read by `public/theme.js`, which applies the theme before the bundle loads. */
export const THEME_STORAGE_KEY = 'rem-home.theme';

export const themePreferences = ['system', 'light', 'dark'] as const;
export type ThemePreference = (typeof themePreferences)[number];

const DARK_COLOR_SCHEME_QUERY = '(prefers-color-scheme: dark)';

/** Only an explicit choice is stored: no value (or an unknown one) means "follow the system". */
const storedThemeSchema = z.enum(['light', 'dark']);

export function readThemePreference(): ThemePreference {
  const stored = storedThemeSchema.safeParse(readPreference(THEME_STORAGE_KEY));
  return stored.success ? stored.data : 'system';
}

export function saveThemePreference(preference: ThemePreference): void {
  writePreference(THEME_STORAGE_KEY, preference === 'system' ? null : preference);
}

function systemPrefersDark(): boolean {
  return window.matchMedia(DARK_COLOR_SCHEME_QUERY).matches;
}

/** Puts exactly one of the `light`/`dark` classes on `<html>`; the palette in index.css follows it. */
export function applyTheme(preference: ThemePreference): void {
  const dark = preference === 'dark' || (preference === 'system' && systemPrefersDark());
  const root = document.documentElement;
  root.classList.toggle('dark', dark);
  root.classList.toggle('light', !dark);
}

/** Follows live changes of the system theme while the preference is "system"; returns the unsubscribe. */
export function watchSystemTheme(): () => void {
  const media = window.matchMedia(DARK_COLOR_SCHEME_QUERY);
  const onChange = () => {
    const preference = readThemePreference();
    if (preference === 'system') {
      applyTheme(preference);
    }
  };
  media.addEventListener('change', onChange);
  return () => {
    media.removeEventListener('change', onChange);
  };
}
