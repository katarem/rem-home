import { useMutation } from '@tanstack/react-query';

import { mutationActionState } from '@/api/mutationActionState';
import type { ActionState } from '@/lib/actionState';

import { logout } from './logout';

type LogoutAction = {
  readonly state: ActionState;
  readonly logout: () => void;
};

/** Logs out and leaves the app for the URL the server returns. */
export function useLogout(): LogoutAction {
  const mutation = useMutation({
    mutationFn: logout,
    onSuccess: (redirectUrl) => {
      window.location.assign(redirectUrl);
    },
  });
  return {
    // After success the browser is already navigating away: keep showing "Logging out…".
    state: mutation.isSuccess ? { status: 'pending' } : mutationActionState(mutation),
    logout: () => {
      mutation.mutate();
    },
  };
}
