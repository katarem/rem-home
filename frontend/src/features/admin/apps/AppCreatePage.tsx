import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router';

import { mutationActionState } from '@/api/mutationActionState';

import { AppForm } from './AppForm';
import { useCreateApp } from './useAdminApps';

/** Creates an app and goes back to the list, where it now appears. */
export function AppCreatePage() {
  const { t } = useTranslation('admin');
  const navigate = useNavigate();
  const createApp = useCreateApp();

  return (
    <div className="grid gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">{t('appCreate.title')}</h1>
      <AppForm
        submitState={mutationActionState(createApp)}
        onSubmit={(request) => {
          createApp.mutate(request, {
            onSuccess: () => {
              void navigate('/admin/apps');
            },
          });
        }}
        onCancel={() => {
          void navigate('/admin/apps');
        }}
      />
    </div>
  );
}
