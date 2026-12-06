import { createBrowserRouter } from 'react-router';

import { getRouterBasename } from '@/lib/basePath';

import { appRoutes } from './routes';

/** Browser router mounted on the sub-path of `<base href>`, so deep links work under any context path. */
export function createAppRouter(): ReturnType<typeof createBrowserRouter> {
  return createBrowserRouter(appRoutes, { basename: getRouterBasename() });
}
