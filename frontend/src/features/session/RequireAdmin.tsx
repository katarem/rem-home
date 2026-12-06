import type { ReactNode } from 'react';

import { FullPageState } from '@/components/FullPageState';
import { NotAuthorized } from '@/features/admin/NotAuthorized';

import { useMe } from './useMe';

type RequireAdminProps = {
  children: ReactNode;
};

/**
 * Renders the administration area only for administrators. It only hides the UI: the server enforces
 * the same rule on every `/api/admin/**` request.
 */
export function RequireAdmin({ children }: RequireAdminProps) {
  const me = useMe();

  if (me.data === undefined) {
    return me.isError ? (
      <FullPageState
        status="error"
        onRetry={() => {
          void me.refetch();
        }}
      />
    ) : (
      <FullPageState status="loading" />
    );
  }
  if (!me.data.admin) {
    return <NotAuthorized />;
  }
  return children;
}
