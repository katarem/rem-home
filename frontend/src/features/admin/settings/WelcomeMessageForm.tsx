import { zodResolver } from '@hookform/resolvers/zod';
import { useId } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { useTranslation } from 'react-i18next';
import { z } from 'zod';

import { ActionFeedback } from '@/components/ActionFeedback';
import { FormField } from '@/components/FormField';
import { Button } from '@/components/ui/Button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/Card';
import { Textarea } from '@/components/ui/Textarea';
import type { ActionState } from '@/lib/actionState';
import { cn } from '@/lib/cn';

/** `SettingsRequest.welcomeMessage` limit of the REST contract. */
const WELCOME_MESSAGE_MAX_LENGTH = 500;

const welcomeMessageSchema = z.object({
  welcomeMessage: z.string().max(WELCOME_MESSAGE_MAX_LENGTH),
});

type WelcomeMessageFormProps = {
  welcomeMessage: string;
  saveState: ActionState;
  onSave: (welcomeMessage: string) => void;
};

/** Edits the welcome message shown on the home page (empty = localized default greeting). */
export function WelcomeMessageForm({ welcomeMessage, saveState, onSave }: WelcomeMessageFormProps) {
  const { t } = useTranslation(['admin', 'common']);
  const id = useId();
  const counterId = `${id}-counter`;
  const {
    register,
    control,
    handleSubmit,
    formState: { errors },
  } = useForm({
    resolver: zodResolver(welcomeMessageSchema),
    defaultValues: { welcomeMessage },
  });
  const length = useWatch({ control, name: 'welcomeMessage' }).length;
  const isTooLong = length > WELCOME_MESSAGE_MAX_LENGTH;
  const isPending = saveState.status === 'pending';

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t('settings.welcome.title')}</CardTitle>
        <CardDescription>{t('settings.welcome.description')}</CardDescription>
      </CardHeader>
      <CardContent>
        <form
          noValidate
          className="grid gap-4"
          onSubmit={(event) => {
            void handleSubmit((values) => {
              onSave(values.welcomeMessage);
            })(event);
          }}
        >
          <FormField
            id={id}
            label={t('settings.welcome.label')}
            hint={t('settings.welcome.hint')}
            error={errors.welcomeMessage === undefined ? undefined : t('settings.welcome.tooLong')}
          >
            {(controlProps) => (
              <Textarea
                rows={4}
                {...controlProps}
                aria-describedby={`${controlProps['aria-describedby'] ?? ''} ${counterId}`.trim()}
                {...register('welcomeMessage')}
              />
            )}
          </FormField>
          <p
            id={counterId}
            className={cn('text-sm', isTooLong ? 'text-destructive' : 'text-muted-foreground')}
          >
            {t('settings.welcome.counter', { length, max: WELCOME_MESSAGE_MAX_LENGTH })}
          </p>
          <div>
            <Button type="submit" disabled={isPending}>
              {isPending
                ? t('actions.saving', { ns: 'common' })
                : t('actions.save', { ns: 'common' })}
            </Button>
          </div>
          <ActionFeedback state={saveState} successMessage={t('settings.welcome.success')} />
        </form>
      </CardContent>
    </Card>
  );
}
