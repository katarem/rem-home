import { Trash2 } from 'lucide-react';
import { useId } from 'react';
import { useTranslation } from 'react-i18next';

import { ActionFeedback } from '@/components/ActionFeedback';
import { ImageUploadForm } from '@/components/ImageUploadForm';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/Card';
import type { ActionState } from '@/lib/actionState';

/** Wallpaper upload limits of the REST contract (`PUT /api/admin/settings/wallpaper`). */
const WALLPAPER_MAX_BYTES = 10 * 1024 * 1024;
const WALLPAPER_ACCEPT = 'image/png,image/jpeg,image/gif,image/webp,image/svg+xml';

type WallpaperFormProps = {
  wallpaperUrl: string | null;
  uploadState: ActionState;
  removeState: ActionState;
  onUpload: (file: File) => void;
  onRemove: () => void;
};

/** Shows the current wallpaper and lets the administrator replace or remove it. */
export function WallpaperForm({
  wallpaperUrl,
  uploadState,
  removeState,
  onUpload,
  onRemove,
}: WallpaperFormProps) {
  const { t } = useTranslation('admin');
  const id = useId();
  const isRemoving = removeState.status === 'pending';

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t('settings.wallpaper.title')}</CardTitle>
        <CardDescription>{t('settings.wallpaper.description')}</CardDescription>
      </CardHeader>
      <CardContent className="grid gap-6">
        {wallpaperUrl === null ? (
          <p className="text-sm text-muted-foreground">{t('settings.wallpaper.none')}</p>
        ) : (
          <div className="grid gap-3">
            <img
              src={wallpaperUrl}
              alt={t('settings.wallpaper.previewAlt')}
              width={320}
              height={180}
              loading="lazy"
              decoding="async"
              className="aspect-video w-full max-w-xs rounded-lg border object-cover"
            />
            <div>
              <Button variant="outline" disabled={isRemoving} onClick={onRemove}>
                <Trash2 aria-hidden="true" />
                {t('settings.wallpaper.remove')}
              </Button>
            </div>
          </div>
        )}
        <ActionFeedback state={removeState} successMessage={t('settings.wallpaper.removed')} />
        <ImageUploadForm
          id={`${id}-upload`}
          label={t('settings.wallpaper.upload.label')}
          hint={t('settings.wallpaper.upload.hint')}
          accept={WALLPAPER_ACCEPT}
          maxBytes={WALLPAPER_MAX_BYTES}
          tooLargeMessage={t('settings.wallpaper.upload.tooLarge')}
          submitLabel={t('settings.wallpaper.upload.submit')}
          successMessage={t('settings.wallpaper.upload.success')}
          state={uploadState}
          onUpload={onUpload}
        />
      </CardContent>
    </Card>
  );
}
