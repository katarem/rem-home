import { useTranslation } from 'react-i18next';

import { FullPageState } from '@/components/FullPageState';

/**
 * Shown when a route fails to render or to load its code, typically a stale tab whose page chunks
 * were replaced by a new version: reloading the page fetches the current ones.
 */
export function RouteErrorPage() {
  const { t } = useTranslation();

  return (
    <FullPageState
      status="error"
      message={t('state.pageError')}
      onRetry={() => {
        window.location.reload();
      }}
    />
  );
}
