import { Trash2 } from 'lucide-react';
import { useId } from 'react';
import { useTranslation } from 'react-i18next';

import { ActionFeedback } from '@/components/ActionFeedback';
import { ImageUploadForm } from '@/components/ImageUploadForm';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/Card';
import type { ActionState } from '@/lib/actionState';

/** Favicon upload limits of the REST contract (`PUT /api/admin/settings/favicon`), the same as app icons. */
const FAVICON_MAX_BYTES = 1024 * 1024;
const FAVICON_ACCEPT =
  'image/png,image/jpeg,image/gif,image/webp,image/svg+xml,image/x-icon,image/vnd.microsoft.icon,.ico';

type FaviconFormProps = {
  faviconUrl: string | null;
  uploadState: ActionState;
  removeState: ActionState;
  onUpload: (file: File) => void;
  onRemove: () => void;
};

/** Shows the current favicon and lets the administrator replace or remove it. */
export function FaviconForm({
  faviconUrl,
  uploadState,
  removeState,
  onUpload,
  onRemove,
}: FaviconFormProps) {
  const { t } = useTranslation('admin');
  const id = useId();
  const isRemoving = removeState.status === 'pending';

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t('settings.favicon.title')}</CardTitle>
        <CardDescription>{t('settings.favicon.description')}</CardDescription>
      </CardHeader>
      <CardContent className="grid gap-6">
        {faviconUrl === null ? (
          <p className="text-sm text-muted-foreground">{t('settings.favicon.none')}</p>
        ) : (
          <div className="flex flex-wrap items-center gap-4">
            <img
              src={faviconUrl}
              alt={t('settings.favicon.previewAlt')}
              width={64}
              height={64}
              decoding="async"
              className="size-16 rounded-md border object-contain p-1"
            />
            <Button variant="outline" disabled={isRemoving} onClick={onRemove}>
              <Trash2 aria-hidden="true" />
              {t('settings.favicon.remove')}
            </Button>
          </div>
        )}
        <ActionFeedback state={removeState} successMessage={t('settings.favicon.removed')} />
        <ImageUploadForm
          id={`${id}-upload`}
          label={t('settings.favicon.upload.label')}
          hint={t('settings.favicon.upload.hint')}
          accept={FAVICON_ACCEPT}
          maxBytes={FAVICON_MAX_BYTES}
          tooLargeMessage={t('settings.favicon.upload.tooLarge')}
          submitLabel={t('settings.favicon.upload.submit')}
          successMessage={t('settings.favicon.upload.success')}
          state={uploadState}
          onUpload={onUpload}
        />
      </CardContent>
    </Card>
  );
}
