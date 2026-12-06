import { useFormContext, useWatch } from 'react-hook-form';
import { useTranslation } from 'react-i18next';

import { FormField } from '@/components/FormField';
import { Input } from '@/components/ui/Input';
import { Select } from '@/components/ui/Select';

import type { AppRequest } from './adminAppTypes';
import { iconModes } from './adminAppTypes';
import type { AppFormValues } from './appFormSchema';
import { useAppFormErrorText } from './useAppFormErrorText';

type IconSourceFieldsProps = {
  idPrefix: string;
  /** UPLOAD can only be kept, not chosen: the image itself is uploaded from the icon settings. */
  canKeepUpload: boolean;
};

/** Icon source of an app (part of `AppForm`): automatic, dashboard-icons name or image URL. */
export function IconSourceFields({ idPrefix, canKeepUpload }: IconSourceFieldsProps) {
  const { t } = useTranslation('admin');
  const errorText = useAppFormErrorText();
  const {
    register,
    control,
    formState: { errors },
  } = useFormContext<AppFormValues, unknown, AppRequest>();
  const iconMode = useWatch({ control, name: 'iconMode' });
  const availableModes = iconModes.filter((mode) => mode !== 'UPLOAD' || canKeepUpload);

  return (
    <fieldset className="grid gap-4 rounded-lg border p-4">
      <legend className="px-1 text-sm font-medium">{t('appForm.icon.legend')}</legend>
      <FormField id={`${idPrefix}-icon-mode`} label={t('appForm.icon.mode.label')}>
        {(controlProps) => (
          <Select {...controlProps} {...register('iconMode')}>
            {availableModes.map((mode) => (
              <option key={mode} value={mode}>
                {t(`appForm.icon.modes.${mode}`)}
              </option>
            ))}
          </Select>
        )}
      </FormField>
      {iconMode === 'DASHBOARD_ICON' ? (
        <FormField
          id={`${idPrefix}-icon-ref`}
          label={t('appForm.icon.dashboardIcon.label')}
          hint={t('appForm.icon.dashboardIcon.hint')}
          error={errorText(errors.iconRef?.message)}
        >
          {(controlProps) => (
            <Input autoComplete="off" {...controlProps} {...register('iconRef')} />
          )}
        </FormField>
      ) : null}
      {iconMode === 'URL' ? (
        <FormField
          id={`${idPrefix}-icon-ref`}
          label={t('appForm.icon.url.label')}
          hint={t('appForm.icon.url.hint')}
          error={errorText(errors.iconRef?.message)}
        >
          {(controlProps) => (
            <Input type="url" inputMode="url" {...controlProps} {...register('iconRef')} />
          )}
        </FormField>
      ) : null}
    </fieldset>
  );
}
