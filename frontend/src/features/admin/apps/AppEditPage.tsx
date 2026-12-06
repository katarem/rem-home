import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';

import { isApiError } from '@/api/apiError';
import { PageState } from '@/components/PageState';
import { buttonVariants } from '@/components/ui/buttonVariants';

import { AppEditor } from './AppEditor';
import { useAdminApp } from './useAdminApps';

/** Loads the app of the `:id` route parameter and shows its editor. */
export function AppEditPage() {
  const { t } = useTranslation('admin');
  const { id = '' } = useParams();
  const app = useAdminApp(id);

  if (app.data !== undefined) {
    // Keyed by id so that moving to another app starts with fresh forms and action states.
    return <AppEditor key={app.data.id} app={app.data} />;
  }
  if (isApiError(app.error, 404)) {
    return (
      <div className="grid justify-items-center gap-4">
        <PageState status="empty" message={t('appEdit.notFound')} />
        <Link to="/admin/apps" className={buttonVariants({ variant: 'outline' })}>
          {t('appEdit.backToList')}
        </Link>
      </div>
    );
  }
  if (app.isError) {
    return (
      <PageState
        status="error"
        message={t('appEdit.error')}
        onRetry={() => {
          void app.refetch();
        }}
      />
    );
  }
  return <PageState status="loading" />;
}
