import { zodResolver } from '@hookform/resolvers/zod';
import { useId } from 'react';
import { FormProvider, useForm } from 'react-hook-form';
import { useTranslation } from 'react-i18next';

import { ActionFeedback } from '@/components/ActionFeedback';
import { FormField } from '@/components/FormField';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Label } from '@/components/ui/Label';
import { Textarea } from '@/components/ui/Textarea';
import type { ActionState } from '@/lib/actionState';

import type { AdminApp, AppRequest } from './adminAppTypes';
import { appFormSchema, toAppFormValues } from './appFormSchema';
import { IconSourceFields } from './IconSourceFields';
import { useAppFormErrorText } from './useAppFormErrorText';

type AppFormProps = {
  /** App being edited; omit it to create a new one. */
  app?: AdminApp;
  submitState: ActionState;
  onSubmit: (request: AppRequest) => void;
  onCancel: () => void;
};

/** Create/edit form of an app; submits a validated `AppRequest`. */
export function AppForm({ app, submitState, onSubmit, onCancel }: AppFormProps) {
  const { t } = useTranslation(['admin', 'common']);
  const errorText = useAppFormErrorText();
  const idPrefix = useId();
  const form = useForm({
    resolver: zodResolver(appFormSchema),
    defaultValues: toAppFormValues(app),
  });
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = form;
  const isPending = submitState.status === 'pending';
  const newTabHintId = `${idPrefix}-new-tab-hint`;

  return (
    <FormProvider {...form}>
      <form
        noValidate
        className="grid max-w-2xl gap-6"
        onSubmit={(event) => {
          void handleSubmit((request) => {
            onSubmit(request);
          })(event);
        }}
      >
        <FormField
          id={`${idPrefix}-name`}
          label={t('appForm.name.label')}
          error={errorText(errors.name?.message)}
        >
          {(control) => <Input autoComplete="off" {...control} {...register('name')} />}
        </FormField>
        <FormField
          id={`${idPrefix}-url`}
          label={t('appForm.url.label')}
          hint={t('appForm.url.hint')}
          error={errorText(errors.url?.message)}
        >
          {(control) => <Input type="url" inputMode="url" {...control} {...register('url')} />}
        </FormField>
        <FormField
          id={`${idPrefix}-description`}
          label={t('appForm.description.label')}
          hint={t('appForm.description.hint')}
          error={errorText(errors.description?.message)}
        >
          {(control) => <Textarea rows={3} {...control} {...register('description')} />}
        </FormField>
        <FormField
          id={`${idPrefix}-groups`}
          label={t('appForm.requiredGroups.label')}
          hint={t('appForm.requiredGroups.hint')}
          error={errorText(errors.requiredGroups?.message)}
        >
          {(control) => <Input autoComplete="off" {...control} {...register('requiredGroups')} />}
        </FormField>
        <FormField
          id={`${idPrefix}-sort-order`}
          label={t('appForm.sortOrder.label')}
          hint={t('appForm.sortOrder.hint')}
          error={errorText(errors.sortOrder?.message)}
        >
          {(control) => (
            <Input
              type="number"
              step={1}
              className="max-w-40"
              {...control}
              {...register('sortOrder')}
            />
          )}
        </FormField>
        <div className="flex items-start gap-3">
          <input
            id={`${idPrefix}-new-tab`}
            type="checkbox"
            aria-describedby={newTabHintId}
            className="mt-0.5 size-4 shrink-0 accent-primary outline-none focus-visible:ring-[3px] focus-visible:ring-ring/50"
            {...register('openInNewTab')}
          />
          <div className="grid gap-1.5">
            <Label htmlFor={`${idPrefix}-new-tab`}>{t('appForm.openInNewTab.label')}</Label>
            <p id={newTabHintId} className="text-sm text-muted-foreground">
              {t('appForm.openInNewTab.hint')}
            </p>
          </div>
        </div>
        <IconSourceFields idPrefix={idPrefix} canKeepUpload={app?.icon.mode === 'UPLOAD'} />
        <div className="flex flex-wrap items-center gap-3">
          <Button type="submit" disabled={isPending}>
            {isPending ? t('actions.saving', { ns: 'common' }) : t('appForm.submit')}
          </Button>
          <Button variant="outline" onClick={onCancel}>
            {t('actions.cancel', { ns: 'common' })}
          </Button>
        </div>
        <ActionFeedback state={submitState} successMessage={t('appForm.saved')} />
      </form>
    </FormProvider>
  );
}
