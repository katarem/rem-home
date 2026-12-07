import { describe, expect, it, vi } from 'vitest';

import { stubColorScheme } from '@/test/colorScheme';

import themeScript from '../../../public/theme.js?raw';
import { saveThemePreference, THEME_STORAGE_KEY } from './theme';

/** Runs the real script that index.html loads before the first paint. */
function runThemeScript(): void {
  // Executing the shipped bootstrap script is the point of this test (it cannot be imported as a module).
  // eslint-disable-next-line @typescript-eslint/no-implied-eval
  const script = new Function(themeScript);
  Reflect.apply(script, undefined, []);
}

function rootClasses(): string[] {
  return [...document.documentElement.classList];
}

describe('theme.js bootstrap script', () => {
  it.each([
    ['dark', 'light', 'dark'],
    ['light', 'dark', 'light'],
    [null, 'dark', 'dark'],
    [null, 'light', 'light'],
  ] as const)(
    'with stored preference %s and a %s system theme it sets the %s class',
    (stored, system, expected) => {
      stubColorScheme(system);
      if (stored !== null) {
        localStorage.setItem(THEME_STORAGE_KEY, stored);
      }

      runThemeScript();

      expect(rootClasses()).toEqual([expected]);
    },
  );

  it('follows the system theme when the storage cannot be read', () => {
    stubColorScheme('dark');
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('Storage is disabled', 'SecurityError');
    });

    expect(runThemeScript).not.toThrow();
    expect(rootClasses()).toEqual(['dark']);
  });

  it('reads the key the preferences dialog writes', () => {
    stubColorScheme('light');
    saveThemePreference('dark');

    runThemeScript();

    expect(rootClasses()).toEqual(['dark']);
  });

  it('replaces the class of a previous run', () => {
    stubColorScheme('light');
    document.documentElement.classList.add('dark');

    runThemeScript();

    expect(rootClasses()).toEqual(['light']);
  });
});
