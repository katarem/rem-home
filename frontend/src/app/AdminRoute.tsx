import { Outlet } from 'react-router';

import { AdminLayout } from '@/features/admin/AdminLayout';
import { RequireAdmin } from '@/features/session/RequireAdmin';

/** Parent route of the administration pages. */
export function AdminRoute() {
  return (
    <RequireAdmin>
      <AdminLayout>
        <Outlet />
      </AdminLayout>
    </RequireAdmin>
  );
}
