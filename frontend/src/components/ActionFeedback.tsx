import { useTranslation } from 'react-i18next';

import type { ActionState } from '@/lib/actionState';

type ActionFeedbackProps = {
  state: ActionState;
  successMessage: string;
  /** Shown when the server rejects a file as too large; it names the limit of the specific form. */
  tooLargeMessage?: string;
};

/** Announces the outcome of a form action: a polite status on success and an alert on failure. */
export function ActionFeedback({ state, successMessage, tooLargeMessage }: ActionFeedbackProps) {
  const { t } = useTranslation();

  if (state.status === 'success') {
    return (
      <p role="status" className="text-sm text-muted-foreground">
        {successMessage}
      </p>
    );
  }
  if (state.status !== 'error') {
    return null;
  }

  const messages = {
    tooLarge: tooLargeMessage ?? t('state.error'),
    unsupportedType: t('upload.unsupportedType'),
    unknown: t('state.error'),
  } as const satisfies Record<typeof state.reason, string>;

  return (
    <p role="alert" className="text-sm text-destructive">
      {messages[state.reason]}
    </p>
  );
}
