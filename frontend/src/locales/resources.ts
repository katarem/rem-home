import adminEn from './en/admin.json';
import commonEn from './en/common.json';
import homeEn from './en/home.json';
import adminEs from './es/admin.json';
import commonEs from './es/common.json';
import homeEs from './es/home.json';

export const supportedLanguages = ['en', 'es'] as const;
export type SupportedLanguage = (typeof supportedLanguages)[number];

export const fallbackLanguage: SupportedLanguage = 'en';

export const namespaces = ['common', 'home', 'admin'] as const;
export const defaultNamespace = 'common';

const en = { common: commonEn, home: homeEn, admin: adminEn } as const;

// Typed against the English bundle so a key missing in Spanish fails the type-check;
// locales.test.ts also catches extra keys and empty values.
const es: typeof en = { common: commonEs, home: homeEs, admin: adminEs };

export const resources = { en, es } as const;
