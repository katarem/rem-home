import i18next, { type i18n as I18n } from 'i18next';
import LanguageDetector from 'i18next-browser-languagedetector';
import { initReactI18next } from 'react-i18next';

import { LANGUAGE_STORAGE_KEY } from './features/preferences/language';
import {
  defaultNamespace,
  fallbackLanguage,
  namespaces,
  resources,
  supportedLanguages,
} from './locales/resources';

/**
 * Creates an i18next instance whose language is the one chosen in this browser (user menu → Settings) or,
 * by default, the browser preferences, falling back to English. Resources are bundled, so the instance is
 * ready synchronously.
 */
export function createI18n(): I18n {
  const instance = i18next.createInstance();
  void instance
    .use(LanguageDetector)
    .use(initReactI18next)
    .init({
      resources,
      supportedLngs: supportedLanguages,
      fallbackLng: fallbackLanguage,
      load: 'languageOnly',
      ns: namespaces,
      defaultNS: defaultNamespace,
      initAsync: false,
      // Only an explicit choice is stored (by changeLanguagePreference): with `caches: []` automatic
      // detection never writes it, so without a choice the language keeps following the browser.
      detection: {
        order: ['localStorage', 'navigator'],
        lookupLocalStorage: LANGUAGE_STORAGE_KEY,
        caches: [],
      },
      interpolation: { escapeValue: false },
    });
  return instance;
}

export const i18n = createI18n();

i18n.on('languageChanged', () => {
  document.documentElement.lang = i18n.resolvedLanguage ?? fallbackLanguage;
});
document.documentElement.lang = i18n.resolvedLanguage ?? fallbackLanguage;
