import { Pencil, Trash2 } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { AppIcon } from '@/components/AppIcon';
import { Button } from '@/components/ui/Button';
import { buttonVariants } from '@/components/ui/buttonVariants';

import type { AdminApp } from './adminAppTypes';

type AppListProps = {
  apps: readonly AdminApp[];
  onDelete: (app: AdminApp) => void;
};

/** Every configured app, with who can see it and how it opens, plus edit and delete actions. */
export function AppList({ apps, onDelete }: AppListProps) {
  const { t } = useTranslation(['admin', 'common']);

  return (
    <ul aria-label={t('apps.title')} className="grid gap-3">
      {apps.map((app) => (
        <li
          key={app.id}
          className="flex flex-wrap items-center gap-4 rounded-xl border bg-card p-4 text-card-foreground"
        >
          <AppIcon name={app.name} src={app.icon.imageUrl} />
          <div className="grid min-w-0 flex-1 basis-48 gap-1">
            <p className="truncate font-medium">{app.name}</p>
            <p className="truncate text-sm text-muted-foreground">{app.url}</p>
            <p className="text-xs text-muted-foreground">
              {app.requiredGroups.length === 0
                ? t('apps.visibleToEveryone')
                : t('apps.visibleToGroups', { groups: app.requiredGroups.join(', ') })}
              {' · '}
              {app.openInNewTab ? t('apps.opensInNewTab') : t('apps.opensInSameTab')}
              {' · '}
              {t('apps.sortOrder', { value: app.sortOrder })}
            </p>
          </div>
          <div className="flex gap-2">
            <Link
              to={`/admin/apps/${app.id}`}
              aria-label={t('apps.editLabel', { name: app.name })}
              className={buttonVariants({ variant: 'outline', size: 'sm' })}
            >
              <Pencil aria-hidden="true" />
              {t('actions.edit', { ns: 'common' })}
            </Link>
            <Button
              variant="outline"
              size="sm"
              aria-label={t('apps.deleteLabel', { name: app.name })}
              onClick={() => {
                onDelete(app);
              }}
            >
              <Trash2 aria-hidden="true" />
              {t('actions.delete', { ns: 'common' })}
            </Button>
          </div>
        </li>
      ))}
    </ul>
  );
}
