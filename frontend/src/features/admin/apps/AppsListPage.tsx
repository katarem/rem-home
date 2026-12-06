import { Plus } from 'lucide-react';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { mutationActionState } from '@/api/mutationActionState';
import { PageState } from '@/components/PageState';
import { buttonVariants } from '@/components/ui/buttonVariants';

import type { AdminApp } from './adminAppTypes';
import { AppList } from './AppList';
import { DeleteAppDialog } from './DeleteAppDialog';
import { useAdminAppList, useDeleteApp } from './useAdminApps';

/** Administration of the launcher apps: list, create, edit and delete. */
export function AppsListPage() {
  const { t } = useTranslation('admin');
  const apps = useAdminAppList();
  const deleteApp = useDeleteApp();
  const [appToDelete, setAppToDelete] = useState<AdminApp | null>(null);

  function renderApps() {
    if (apps.data !== undefined) {
      return apps.data.length === 0 ? (
        <PageState status="empty" message={t('apps.empty')} />
      ) : (
        <AppList
          apps={apps.data}
          onDelete={(app) => {
            deleteApp.reset();
            setAppToDelete(app);
          }}
        />
      );
    }
    if (apps.isError) {
      return (
        <PageState
          status="error"
          message={t('apps.error')}
          onRetry={() => {
            void apps.refetch();
          }}
        />
      );
    }
    return <PageState status="loading" />;
  }

  return (
    <div className="grid gap-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="text-2xl font-semibold tracking-tight">{t('apps.title')}</h1>
        <Link to="/admin/apps/new" className={buttonVariants()}>
          <Plus aria-hidden="true" />
          {t('apps.add')}
        </Link>
      </div>
      <p role="status" className="text-sm text-muted-foreground empty:hidden">
        {deleteApp.isSuccess ? t('apps.deleteDialog.success') : null}
      </p>
      {renderApps()}
      <DeleteAppDialog
        app={appToDelete}
        state={mutationActionState(deleteApp)}
        onConfirm={(app) => {
          deleteApp.mutate(app.id, {
            onSuccess: () => {
              setAppToDelete(null);
            },
          });
        }}
        onCancel={() => {
          setAppToDelete(null);
        }}
      />
    </div>
  );
}
