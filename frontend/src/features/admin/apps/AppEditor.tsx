import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router';

import { mutationActionState } from '@/api/mutationActionState';

import type { AdminApp } from './adminAppTypes';
import { AppForm } from './AppForm';
import { IconSettings } from './IconSettings';
import { useRefreshAppIcon, useUpdateApp, useUploadAppIcon } from './useAdminApps';

type AppEditorProps = {
  app: AdminApp;
};

/** Edit form and icon settings of an existing app. */
export function AppEditor({ app }: AppEditorProps) {
  const { t } = useTranslation('admin');
  const navigate = useNavigate();
  const updateApp = useUpdateApp(app.id);
  const uploadIcon = useUploadAppIcon(app.id);
  const refreshIcon = useRefreshAppIcon(app.id);

  return (
    <div className="grid gap-8">
      <h1 className="text-2xl font-semibold tracking-tight break-words">
        {t('appEdit.title', { name: app.name })}
      </h1>
      <AppForm
        // An icon upload switches the icon source to UPLOAD: start the form again from the saved app so
        // that saving it later keeps the uploaded icon instead of going back to the previous source.
        key={app.icon.mode}
        app={app}
        submitState={mutationActionState(updateApp)}
        onSubmit={(request) => {
          updateApp.mutate(request);
        }}
        onCancel={() => {
          void navigate('/admin/apps');
        }}
      />
      <IconSettings
        appName={app.name}
        icon={app.icon}
        uploadState={mutationActionState(uploadIcon)}
        refreshState={mutationActionState(refreshIcon)}
        onUpload={(file) => {
          refreshIcon.reset();
          uploadIcon.mutate(file);
        }}
        onRefresh={() => {
          uploadIcon.reset();
          refreshIcon.mutate();
        }}
      />
    </div>
  );
}
