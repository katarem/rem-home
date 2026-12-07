import { useTranslation } from 'react-i18next';

import { mutationActionState } from '@/api/mutationActionState';
import { PageState } from '@/components/PageState';

import { FaviconForm } from './FaviconForm';
import {
  useAdminSettings,
  useRemoveFavicon,
  useRemoveWallpaper,
  useUpdateWelcomeMessage,
  useUploadFavicon,
  useUploadWallpaper,
} from './useAdminSettings';
import { WallpaperForm } from './WallpaperForm';
import { WelcomeMessageForm } from './WelcomeMessageForm';

/** Instance settings: welcome message, wallpaper and favicon. */
export function SettingsPage() {
  const { t } = useTranslation('admin');
  const settings = useAdminSettings();
  const updateWelcomeMessage = useUpdateWelcomeMessage();
  const uploadWallpaper = useUploadWallpaper();
  const removeWallpaper = useRemoveWallpaper();
  const uploadFavicon = useUploadFavicon();
  const removeFavicon = useRemoveFavicon();

  function renderSettings() {
    if (settings.data !== undefined) {
      return (
        <>
          <WelcomeMessageForm
            welcomeMessage={settings.data.welcomeMessage}
            saveState={mutationActionState(updateWelcomeMessage)}
            onSave={(welcomeMessage) => {
              updateWelcomeMessage.mutate(welcomeMessage);
            }}
          />
          <WallpaperForm
            wallpaperUrl={settings.data.wallpaperUrl}
            uploadState={mutationActionState(uploadWallpaper)}
            removeState={mutationActionState(removeWallpaper)}
            onUpload={(file) => {
              removeWallpaper.reset();
              uploadWallpaper.mutate(file);
            }}
            onRemove={() => {
              uploadWallpaper.reset();
              removeWallpaper.mutate();
            }}
          />
          <FaviconForm
            faviconUrl={settings.data.faviconUrl}
            uploadState={mutationActionState(uploadFavicon)}
            removeState={mutationActionState(removeFavicon)}
            onUpload={(file) => {
              removeFavicon.reset();
              uploadFavicon.mutate(file);
            }}
            onRemove={() => {
              uploadFavicon.reset();
              removeFavicon.mutate();
            }}
          />
        </>
      );
    }
    if (settings.isError) {
      return (
        <PageState
          status="error"
          message={t('settings.error')}
          onRetry={() => {
            void settings.refetch();
          }}
        />
      );
    }
    return <PageState status="loading" />;
  }

  return (
    <div className="grid gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">{t('settings.title')}</h1>
      {renderSettings()}
    </div>
  );
}
