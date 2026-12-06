import { useTranslation } from 'react-i18next';

import { cn } from '@/lib/cn';

/** Placeholder administrators can use in the welcome message to insert the user's name. */
const NAME_PLACEHOLDER = '{name}';

type WelcomeMessageProps = {
  /** Message configured by the administrator; empty means "use the default greeting". */
  message: string;
  displayName: string;
  className?: string;
};

/** Page heading of the home: always plain text (React escapes it), never interpreted as HTML. */
export function WelcomeMessage({ message, displayName, className }: WelcomeMessageProps) {
  const { t } = useTranslation('home');
  const text =
    message.trim() === ''
      ? t('welcome.default', { name: displayName })
      : message.replaceAll(NAME_PLACEHOLDER, displayName);

  return (
    <h1
      className={cn(
        'text-center text-3xl font-semibold tracking-tight text-balance whitespace-pre-line sm:text-4xl',
        className,
      )}
    >
      {text}
    </h1>
  );
}
