import { afterEach, describe, expect, it, vi } from 'vitest';

import { createI18n, i18n } from './i18n';

function preferBrowserLanguages(languages: readonly string[]): void {
  vi.spyOn(navigator, 'languages', 'get').mockReturnValue(languages);
  vi.spyOn(navigator, 'language', 'get').mockReturnValue(languages[0] ?? '');
}

describe('i18n', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('uses Spanish when the browser prefers a Spanish locale', () => {
    preferBrowserLanguages(['es-ES', 'en']);

    const instance = createI18n();

    expect(instance.resolvedLanguage).toBe('es');
    expect(instance.t('actions.logout')).toBe('Cerrar sesión');
  });

  it('falls back to English when the browser language is not supported', () => {
    preferBrowserLanguages(['fr-FR']);

    const instance = createI18n();

    expect(instance.resolvedLanguage).toBe('en');
    expect(instance.t('actions.logout')).toBe('Log out');
  });

  it('translates every namespace in Spanish', async () => {
    await i18n.changeLanguage('es');

    expect(i18n.t('actions.logout')).toBe('Cerrar sesión');
    expect(i18n.t('home:apps.label')).toBe('Aplicaciones');
    expect(i18n.t('admin:title')).toBe('Administración');
  });

  it('keeps the document language in sync with the active language', async () => {
    await i18n.changeLanguage('es');

    expect(document.documentElement.lang).toBe('es');
  });
});
