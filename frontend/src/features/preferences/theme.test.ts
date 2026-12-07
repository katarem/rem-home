import { describe, expect, it } from 'vitest';

import { stubColorScheme } from '@/test/colorScheme';

import {
  applyTheme,
  readThemePreference,
  saveThemePreference,
  THEME_STORAGE_KEY,
  watchSystemTheme,
} from './theme';

function themeClasses(): string[] {
  return [...document.documentElement.classList].filter((name) => /^(light|dark)$/.test(name));
}

describe('theme', () => {
  it.each([
    ['light', 'light', ['light']],
    ['dark', 'light', ['dark']],
    ['system', 'dark', ['dark']],
    ['system', 'light', ['light']],
    ['light', 'dark', ['light']],
  ] as const)(
    'applies exactly one theme class for the %s preference with a %s system theme',
    (preference, system, expected) => {
      stubColorScheme(system);
      document.documentElement.classList.add('light', 'dark');

      applyTheme(preference);

      expect(themeClasses()).toEqual(expected);
    },
  );

  it('stores explicit choices and forgets the key for "system"', () => {
    saveThemePreference('dark');
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
    expect(readThemePreference()).toBe('dark');

    saveThemePreference('system');
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBeNull();
    expect(readThemePreference()).toBe('system');
  });

  it('treats an unknown stored value as "system"', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'sepia');

    expect(readThemePreference()).toBe('system');
  });

  it('follows system theme changes while the preference is "system"', () => {
    const system = stubColorScheme('light');
    applyTheme('system');
    const unsubscribe = watchSystemTheme();

    system.change('dark');
    expect(themeClasses()).toEqual(['dark']);

    system.change('light');
    expect(themeClasses()).toEqual(['light']);
    unsubscribe();
  });

  it('ignores system theme changes when a theme was chosen', () => {
    const system = stubColorScheme('light');
    saveThemePreference('light');
    applyTheme('light');
    const unsubscribe = watchSystemTheme();

    system.change('dark');

    expect(themeClasses()).toEqual(['light']);
    unsubscribe();
  });

  it('stops following the system theme after unsubscribing', () => {
    const system = stubColorScheme('light');
    applyTheme('system');
    const unsubscribe = watchSystemTheme();

    unsubscribe();
    system.change('dark');

    expect(themeClasses()).toEqual(['light']);
  });
});
