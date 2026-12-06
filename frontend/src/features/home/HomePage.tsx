import type { UseQueryResult } from '@tanstack/react-query';

import { UserMenu } from '@/features/session/UserMenu';
import type { Me } from '@/features/session/sessionTypes';
import { useMe } from '@/features/session/useMe';

import type { Home } from './homeTypes';
import { HomeView, type HomeContent } from './HomeView';
import { useHome } from './useHome';

function homeContent(me: UseQueryResult<Me>, home: UseQueryResult<Home>): HomeContent {
  // Data already on screen wins over a failed background refetch.
  if (me.data !== undefined && home.data !== undefined) {
    return { status: 'ready', home: home.data };
  }
  if (me.isError || home.isError) {
    return {
      status: 'error',
      onRetry: () => {
        if (me.isError) {
          void me.refetch();
        }
        if (home.isError) {
          void home.refetch();
        }
      },
    };
  }
  return { status: 'loading' };
}

/** The launcher: the signed-in user's apps, welcome message and wallpaper. */
export function HomePage() {
  const me = useMe();
  const home = useHome();

  return (
    <HomeView
      content={homeContent(me, home)}
      displayName={me.data?.displayName ?? ''}
      userMenu={me.data === undefined ? null : <UserMenu user={me.data} />}
    />
  );
}
