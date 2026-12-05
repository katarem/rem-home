import { useTranslation } from 'react-i18next';

/** Application shell. The router and the feature pages are mounted here in later steps. */
export function RootLayout() {
  const { t } = useTranslation();
  return (
    <main className="mx-auto flex min-h-dvh max-w-6xl flex-col px-4 py-8 sm:px-6">
      <h1 className="text-2xl font-semibold tracking-tight">{t('appName')}</h1>
    </main>
  );
}
