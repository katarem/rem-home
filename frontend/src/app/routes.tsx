import { Navigate, type RouteObject } from 'react-router';

import { HomePage } from '@/features/home/HomePage';

import { AdminRoute } from './AdminRoute';
import { LoadingPage } from './LoadingPage';
import { NotFoundPage } from './NotFoundPage';
import { RouteErrorPage } from './RouteErrorPage';

/** Route table. Paths are relative to the router basename (the sub-path the app is served under). */
export const appRoutes: RouteObject[] = [
  {
    path: '/',
    HydrateFallback: LoadingPage,
    ErrorBoundary: RouteErrorPage,
    children: [
      { index: true, Component: HomePage },
      {
        path: 'admin',
        Component: AdminRoute,
        // Most users never open the administration: its pages are loaded on demand.
        children: [
          { index: true, element: <Navigate to="apps" replace /> },
          {
            path: 'apps',
            lazy: async () => ({
              Component: (await import('@/features/admin/apps/AppsListPage')).AppsListPage,
            }),
          },
          {
            path: 'apps/new',
            lazy: async () => ({
              Component: (await import('@/features/admin/apps/AppCreatePage')).AppCreatePage,
            }),
          },
          {
            path: 'apps/:id',
            lazy: async () => ({
              Component: (await import('@/features/admin/apps/AppEditPage')).AppEditPage,
            }),
          },
          {
            path: 'settings',
            lazy: async () => ({
              Component: (await import('@/features/admin/settings/SettingsPage')).SettingsPage,
            }),
          },
        ],
      },
      { path: '*', Component: NotFoundPage },
    ],
  },
];
