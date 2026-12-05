import i18next, { type i18n as I18n } from 'i18next';
import LanguageDetector from 'i18next-browser-languagedetector';
import { initReactI18next } from 'react-i18next';

import {
  defaultNamespace,
  fallbackLanguage,
  namespaces,
  resources,
  supportedLanguages,
} from './locales/resources';

/**
 * Creates an i18next instance whose language follows the browser preferences, falling back to English.
 * Resources are bundled, so the instance is ready synchronously.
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
      // The language is derived from the browser on every visit and never persisted.
      detection: { order: ['navigator'], caches: [] },
      interpolation: { escapeValue: false },
    });
  return instance;
}

export const i18n = createI18n();

i18n.on('languageChanged', () => {
  document.documentElement.lang = i18n.resolvedLanguage ?? fallbackLanguage;
});
document.documentElement.lang = i18n.resolvedLanguage ?? fallbackLanguage;
