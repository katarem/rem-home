import { LoaderCircle } from 'lucide-react';
import { useTranslation } from 'react-i18next';

import { Button } from '@/components/ui/Button';

type PageStateProps =
  | { status: 'loading'; message?: string }
  | { status: 'empty'; message?: string }
  | { status: 'error'; message?: string; onRetry?: () => void };

const CONTAINER_CLASSES =
  'mx-auto flex max-w-md flex-col items-center gap-4 rounded-xl bg-background/80 px-6 py-10 text-center text-foreground backdrop-blur-sm';

/** Loading, empty and error placeholders shared by every page. */
export function PageState(props: PageStateProps) {
  const { t } = useTranslation();

  switch (props.status) {
    case 'loading':
      return (
        <div role="status" className={CONTAINER_CLASSES}>
          <LoaderCircle aria-hidden="true" className="size-6 animate-spin text-muted-foreground" />
          <p>{props.message ?? t('state.loading')}</p>
        </div>
      );
    case 'empty':
      return (
        <div className={CONTAINER_CLASSES}>
          <p className="text-muted-foreground">{props.message ?? t('state.empty')}</p>
        </div>
      );
    case 'error':
      return (
        <div role="alert" className={CONTAINER_CLASSES}>
          <p>{props.message ?? t('state.error')}</p>
          {props.onRetry === undefined ? null : (
            <Button variant="outline" onClick={props.onRetry}>
              {t('actions.retry')}
            </Button>
          )}
        </div>
      );
    default:
      return props satisfies never;
  }
}
