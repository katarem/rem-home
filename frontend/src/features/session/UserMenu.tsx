import { LogOut, Shield, SlidersHorizontal, UserRound } from 'lucide-react';
import { useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/DropdownMenu';
import { PreferencesDialog } from '@/features/preferences/PreferencesDialog';
import { cn } from '@/lib/cn';
import { initialsOf } from '@/lib/initials';

import type { Me } from './sessionTypes';
import { useLogout } from './useLogout';

type UserMenuProps = {
  user: Pick<Me, 'displayName' | 'email' | 'admin' | 'accountUrl' | 'avatarUrl'>;
};

// Translucent pill: readable both on the default background and on top of any wallpaper (the explicit
// text colour overrides the white text the home uses over a wallpaper).
const PILL_CLASSES =
  'border bg-background/80 text-foreground shadow-sm backdrop-blur-sm dark:bg-background/70';

/**
 * Top-right avatar with the user's picture, or their initials when there is no picture or it cannot be
 * loaded (the picture is decorative: the button is named by its label and title). Its menu shows who is
 * signed in and leads to the browser preferences, the administration (admins only), the identity
 * provider account page and logout.
 */
export function UserMenu({ user }: UserMenuProps) {
  const { t } = useTranslation();
  const { state: logoutState, logout } = useLogout();
  const [preferencesOpen, setPreferencesOpen] = useState(false);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const isLoggingOut = logoutState.status === 'pending';
  const [failedAvatarUrl, setFailedAvatarUrl] = useState<string | null>(null);
  const initials = initialsOf(user.displayName);
  const avatarUrl = user.avatarUrl;
  const showPicture = avatarUrl !== null && avatarUrl !== failedAvatarUrl;

  return (
    <div className="flex flex-col items-end gap-2">
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <button
            ref={triggerRef}
            type="button"
            aria-label={t('session.menuLabel')}
            title={t('session.signedInAs', { name: user.displayName })}
            className={cn(
              PILL_CLASSES,
              'inline-flex size-10 items-center justify-center overflow-hidden rounded-full text-sm font-semibold transition-colors outline-none hover:bg-background focus-visible:ring-[3px] focus-visible:ring-ring/50',
            )}
          >
            {showPicture ? (
              <img
                src={avatarUrl}
                alt=""
                width={40}
                height={40}
                decoding="async"
                onError={() => {
                  setFailedAvatarUrl(avatarUrl);
                }}
                className="size-full rounded-full object-cover"
              />
            ) : initials === '' ? (
              <UserRound aria-hidden="true" className="size-5" />
            ) : (
              <span aria-hidden="true">{initials}</span>
            )}
          </button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end">
          <DropdownMenuLabel className="grid gap-0.5">
            <span className="truncate">{user.displayName}</span>
            {user.email === null ? null : (
              <span className="truncate text-xs font-normal text-muted-foreground">
                {user.email}
              </span>
            )}
          </DropdownMenuLabel>
          <DropdownMenuSeparator />
          <DropdownMenuItem
            onSelect={() => {
              setPreferencesOpen(true);
            }}
          >
            <SlidersHorizontal aria-hidden="true" />
            {t('preferences.menuItem')}
          </DropdownMenuItem>
          {user.admin ? (
            <DropdownMenuItem asChild>
              <Link to="/admin">
                <Shield aria-hidden="true" />
                {t('session.administration')}
              </Link>
            </DropdownMenuItem>
          ) : null}
          {user.accountUrl === null ? null : (
            <DropdownMenuItem asChild>
              <a href={user.accountUrl}>
                <UserRound aria-hidden="true" />
                {t('actions.account')}
              </a>
            </DropdownMenuItem>
          )}
          <DropdownMenuSeparator />
          {/* Only the item is disabled while logging out: the avatar keeps the focus the closing menu returns. */}
          <DropdownMenuItem disabled={isLoggingOut} onSelect={logout}>
            <LogOut aria-hidden="true" />
            {t('actions.logout')}
          </DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>
      {isLoggingOut ? (
        <p role="status" className={cn(PILL_CLASSES, 'rounded-full px-3 py-1 text-sm')}>
          {t('session.loggingOut')}
        </p>
      ) : null}
      {logoutState.status === 'error' ? (
        <p
          role="alert"
          className={cn(PILL_CLASSES, 'rounded-full px-3 py-1 text-sm text-destructive')}
        >
          {t('session.logoutFailed')}
        </p>
      ) : null}
      {/* Outside the menu, so closing the menu does not unmount the dialog it opens. */}
      <PreferencesDialog
        open={preferencesOpen}
        onOpenChange={setPreferencesOpen}
        onCloseAutoFocus={(event) => {
          // The menu item that opened the dialog is gone: return focus to the avatar instead.
          event.preventDefault();
          triggerRef.current?.focus();
        }}
      />
    </div>
  );
}
