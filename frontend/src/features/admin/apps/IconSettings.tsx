import { RefreshCw } from 'lucide-react';
import { useId } from 'react';
import { useTranslation } from 'react-i18next';

import { ActionFeedback } from '@/components/ActionFeedback';
import { AppIcon } from '@/components/AppIcon';
import { ImageUploadForm } from '@/components/ImageUploadForm';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/Card';
import type { ActionState } from '@/lib/actionState';

import type { AdminAppIcon } from './adminAppTypes';

/** Icon upload limits of the REST contract (`PUT /api/admin/apps/{id}/icon`). */
const ICON_MAX_BYTES = 1024 * 1024;
const ICON_ACCEPT =
  'image/png,image/jpeg,image/gif,image/webp,image/svg+xml,image/x-icon,image/vnd.microsoft.icon,.ico';

type IconSettingsProps = {
  appName: string;
  icon: AdminAppIcon;
  uploadState: ActionState;
  refreshState: ActionState;
  onUpload: (file: File) => void;
  onRefresh: () => void;
};

/** Current icon of an existing app, with upload (override) and refresh from its source. */
export function IconSettings({
  appName,
  icon,
  uploadState,
  refreshState,
  onUpload,
  onRefresh,
}: IconSettingsProps) {
  const { t, i18n } = useTranslation('admin');
  const idPrefix = useId();
  const refreshHintId = `${idPrefix}-refresh-hint`;
  const canRefresh = icon.mode !== 'UPLOAD';
  const isRefreshing = refreshState.status === 'pending';
  const updatedAt =
    icon.updatedAt === null
      ? null
      : new Intl.DateTimeFormat(i18n.language, { dateStyle: 'medium', timeStyle: 'short' }).format(
          new Date(icon.updatedAt),
        );

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t('iconSettings.title')}</CardTitle>
        <CardDescription>{t('iconSettings.description')}</CardDescription>
      </CardHeader>
      <CardContent className="grid gap-6">
        <div className="flex items-center gap-4">
          <AppIcon name={appName} src={icon.imageUrl} size="lg" />
          <div className="grid gap-1 text-sm">
            <p className="font-medium break-all">
              {t(`iconSettings.source.${icon.mode}`, { ref: icon.ref ?? '' })}
            </p>
            <p className="text-muted-foreground">
              {icon.imageUrl === null
                ? t('iconSettings.noImage')
                : updatedAt === null
                  ? null
                  : t('iconSettings.updatedAt', { date: updatedAt })}
            </p>
          </div>
        </div>
        <ImageUploadForm
          id={`${idPrefix}-upload`}
          label={t('iconSettings.upload.label')}
          hint={t('iconSettings.upload.hint')}
          accept={ICON_ACCEPT}
          maxBytes={ICON_MAX_BYTES}
          tooLargeMessage={t('iconSettings.upload.tooLarge')}
          submitLabel={t('iconSettings.upload.submit')}
          successMessage={t('iconSettings.upload.success')}
          state={uploadState}
          onUpload={onUpload}
        />
        <div className="grid gap-2">
          <div>
            <Button
              variant="outline"
              disabled={!canRefresh || isRefreshing}
              aria-describedby={refreshHintId}
              onClick={onRefresh}
            >
              <RefreshCw aria-hidden="true" />
              {t('iconSettings.refresh.submit')}
            </Button>
          </div>
          <p id={refreshHintId} className="text-sm text-muted-foreground">
            {canRefresh ? t('iconSettings.refresh.hint') : t('iconSettings.refresh.unavailable')}
          </p>
          <ActionFeedback state={refreshState} successMessage={t('iconSettings.refresh.success')} />
        </div>
      </CardContent>
    </Card>
  );
}
