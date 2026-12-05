import { ExternalLink } from 'lucide-react';
import { useId } from 'react';
import { useTranslation } from 'react-i18next';

import { AppIcon } from '@/components/AppIcon';

import type { HomeApp } from './homeTypes';

type AppTileProps = {
  app: HomeApp;
};

/**
 * Launcher tile. Apps open in the same tab unless the administrator enabled `openInNewTab`; only then the
 * link gets `target="_blank"` with `rel="noopener noreferrer"` so the app cannot reach `window.opener`.
 */
export function AppTile({ app }: AppTileProps) {
  const { t } = useTranslation('home');
  const descriptionId = useId();
  const hasDescription = app.description.trim() !== '';
  const newTabProps = app.openInNewTab
    ? ({ target: '_blank', rel: 'noopener noreferrer' } as const)
    : undefined;

  return (
    <a
      href={app.url}
      {...newTabProps}
      title={hasDescription ? app.description : undefined}
      aria-describedby={hasDescription ? descriptionId : undefined}
      className="group flex h-full flex-col items-center gap-3 rounded-2xl border border-transparent bg-background/80 p-4 text-center text-foreground shadow-sm backdrop-blur-sm transition-[background-color,box-shadow,transform] outline-none hover:-translate-y-0.5 hover:bg-background hover:shadow-md focus-visible:ring-[3px] focus-visible:ring-ring motion-reduce:hover:translate-y-0"
    >
      <AppIcon name={app.name} src={app.iconUrl} size="lg" />
      <span className="line-clamp-2 text-sm font-medium break-words">
        {app.name}
        {app.openInNewTab ? (
          <>
            {' '}
            <span className="sr-only">{t('apps.opensInNewTab')}</span>
            <ExternalLink
              aria-hidden="true"
              className="inline size-3 align-baseline text-muted-foreground"
            />
          </>
        ) : null}
      </span>
      {hasDescription ? (
        // `hidden` keeps the description out of the link name; aria-describedby still reads it.
        <span id={descriptionId} hidden>
          {app.description}
        </span>
      ) : null}
    </a>
  );
}
