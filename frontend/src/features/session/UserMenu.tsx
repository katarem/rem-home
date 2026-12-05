import { LogOut, Settings, UserRound } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';

import { Button } from '@/components/ui/Button';
import type { ActionState } from '@/lib/actionState';

import type { Me } from './sessionTypes';

type UserMenuProps = {
  user: Pick<Me, 'displayName' | 'admin' | 'accountUrl'>;
  logoutState: ActionState;
  onLogout: () => void;
};

const ITEM_CLASSES = 'rounded-full bg-background/80 text-foreground backdrop-blur-sm';

/** Top-right user area: who is signed in, administration (admins only), IdP account page and logout. */
export function UserMenu({ user, logoutState, onLogout }: UserMenuProps) {
  const { t } = useTranslation();
  const isLoggingOut = logoutState.status === 'pending';

  return (
    <div className="flex flex-col items-end gap-2">
      <nav aria-label={t('session.menuLabel')}>
        <ul className="flex flex-wrap items-center justify-end gap-2">
          <li
            className={`${ITEM_CLASSES} flex h-9 items-center gap-2 px-3 text-sm font-medium`}
            title={t('session.signedInAs', { name: user.displayName })}
          >
            <UserRound aria-hidden="true" className="size-4" />
            <span className="sr-only">{t('session.signedInAs', { name: user.displayName })}</span>
            <span aria-hidden="true" className="max-w-40 truncate">
              {user.displayName}
            </span>
          </li>
          {user.admin ? (
            <li>
              <Button asChild variant="ghost" className={ITEM_CLASSES}>
                <Link to="/admin">
                  <Settings aria-hidden="true" />
                  {t('session.administration')}
                </Link>
              </Button>
            </li>
          ) : null}
          {user.accountUrl === null ? null : (
            <li>
              <Button asChild variant="ghost" className={ITEM_CLASSES}>
                <a href={user.accountUrl}>
                  <UserRound aria-hidden="true" />
                  {t('actions.account')}
                </a>
              </Button>
            </li>
          )}
          <li>
            <Button
              variant="ghost"
              className={ITEM_CLASSES}
              disabled={isLoggingOut}
              onClick={onLogout}
            >
              <LogOut aria-hidden="true" />
              {isLoggingOut ? t('session.loggingOut') : t('actions.logout')}
            </Button>
          </li>
        </ul>
      </nav>
      {logoutState.status === 'error' ? (
        <p role="alert" className={`${ITEM_CLASSES} px-3 py-1 text-sm text-destructive`}>
          {t('session.logoutFailed')}
        </p>
      ) : null}
    </div>
  );
}
