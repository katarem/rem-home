import { useId } from 'react';
import { useTranslation } from 'react-i18next';

import { PageState } from '@/components/PageState';

import { AppTile } from './AppTile';
import type { HomeApp } from './homeTypes';

type AppGridProps = {
  apps: readonly HomeApp[];
};

/** Responsive grid of the apps the server allowed for the current user. */
export function AppGrid({ apps }: AppGridProps) {
  const { t } = useTranslation('home');
  const headingId = useId();

  if (apps.length === 0) {
    return <PageState status="empty" message={t('apps.empty')} />;
  }

  return (
    <section aria-labelledby={headingId}>
      <h2 id={headingId} className="sr-only">
        {t('apps.label')}
      </h2>
      <ul className="grid grid-cols-[repeat(auto-fill,minmax(7.5rem,1fr))] gap-4 sm:gap-6">
        {apps.map((app) => (
          <li key={app.id}>
            <AppTile app={app} />
          </li>
        ))}
      </ul>
    </section>
  );
}
