import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';

import { PageState } from '@/components/PageState';
import { cn } from '@/lib/cn';
import { cssUrl } from '@/lib/cssUrl';

import { AppGrid } from './AppGrid';
import type { Home } from './homeTypes';
import { WelcomeMessage } from './WelcomeMessage';

/** What the home can show while its data is being fetched by the container. */
export type HomeContent =
  | { readonly status: 'loading' }
  | { readonly status: 'error'; readonly onRetry: () => void }
  | { readonly status: 'ready'; readonly home: Home };

type HomeViewProps = {
  content: HomeContent;
  displayName: string;
  /** Rendered in the top-right corner (the user menu). */
  userMenu: ReactNode;
};

/** Launcher layout: optional wallpaper, user menu on top, centred welcome and the app grid. */
export function HomeView({ content, displayName, userMenu }: HomeViewProps) {
  const { t } = useTranslation('home');
  const wallpaperUrl = content.status === 'ready' ? content.home.wallpaperUrl : null;
  const hasWallpaper = wallpaperUrl !== null;

  function renderContent(): ReactNode {
    switch (content.status) {
      case 'loading':
        return <PageState status="loading" />;
      case 'error':
        return <PageState status="error" message={t('apps.error')} onRetry={content.onRetry} />;
      case 'ready':
        return (
          <>
            <WelcomeMessage
              message={content.home.welcomeMessage}
              displayName={displayName}
              className={hasWallpaper ? 'drop-shadow-md' : undefined}
            />
            <AppGrid apps={content.home.apps} />
          </>
        );
      default:
        return content satisfies never;
    }
  }

  return (
    <div
      className={cn(
        'relative isolate flex min-h-dvh flex-col bg-cover bg-center',
        hasWallpaper ? 'text-white' : 'bg-linear-to-b from-muted to-background',
      )}
      style={hasWallpaper ? { backgroundImage: cssUrl(wallpaperUrl) } : undefined}
    >
      {hasWallpaper ? (
        // Darkens any wallpaper enough for the light text on top of it to stay readable.
        <div aria-hidden="true" className="absolute inset-0 -z-10 bg-black/45" />
      ) : null}
      <header className="flex justify-end p-4 sm:p-6">{userMenu}</header>
      <main className="mx-auto flex w-full max-w-5xl flex-1 flex-col gap-10 px-4 pt-6 pb-16 sm:px-6 sm:pt-12">
        {renderContent()}
      </main>
    </div>
  );
}
