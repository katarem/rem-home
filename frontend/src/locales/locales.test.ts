import { describe, expect, it } from 'vitest';

import { fallbackLanguage, namespaces, resources, supportedLanguages } from './resources';

type Messages = Readonly<Record<string, unknown>>;

function flatten(messages: Messages, prefix = ''): Map<string, unknown> {
  const entries = new Map<string, unknown>();
  for (const [key, value] of Object.entries(messages)) {
    const path = prefix === '' ? key : `${prefix}.${key}`;
    if (typeof value === 'object' && value !== null && !Array.isArray(value)) {
      for (const [nestedKey, nestedValue] of flatten(value as Messages, path)) {
        entries.set(nestedKey, nestedValue);
      }
    } else {
      entries.set(path, value);
    }
  }
  return entries;
}

function interpolationVariables(message: string): string[] {
  return [...message.matchAll(/\{\{\s*([\w.]+)[^}]*\}\}/g)].map((match) => match[1] ?? '').sort();
}

const translatedLanguages = supportedLanguages.filter((language) => language !== fallbackLanguage);

describe.each(namespaces)('locale namespace "%s"', (namespace) => {
  const reference = flatten(resources[fallbackLanguage][namespace]);

  it(`has non-empty string messages in "${fallbackLanguage}"`, () => {
    for (const [key, value] of reference) {
      expect(typeof value, key).toBe('string');
      expect(value, key).not.toBe('');
    }
  });

  describe.each(translatedLanguages)('in "%s"', (language) => {
    const translated = flatten(resources[language][namespace]);

    it(`has exactly the same keys as "${fallbackLanguage}"`, () => {
      expect([...translated.keys()].sort()).toEqual([...reference.keys()].sort());
    });

    it('has non-empty string messages', () => {
      for (const [key, value] of translated) {
        expect(typeof value, key).toBe('string');
        expect(value, key).not.toBe('');
      }
    });

    it(`uses the same interpolation variables as "${fallbackLanguage}"`, () => {
      for (const [key, value] of reference) {
        expect(interpolationVariables(String(translated.get(key))), key).toEqual(
          interpolationVariables(String(value)),
        );
      }
    });
  });
});
