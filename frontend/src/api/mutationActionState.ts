import type { ActionErrorReason, ActionState } from '@/lib/actionState';

import { isApiError } from './apiError';

type MutationStatus = {
  readonly status: 'idle' | 'pending' | 'success' | 'error';
  readonly error: unknown;
};

/** Why an action failed, from the HTTP status the server answered with. */
export function actionErrorReason(error: unknown): ActionErrorReason {
  if (isApiError(error, 413)) {
    return 'tooLarge';
  }
  if (isApiError(error, 415)) {
    return 'unsupportedType';
  }
  return 'unknown';
}

/** Maps a TanStack mutation to the `ActionState` the presentational forms report to the user. */
export function mutationActionState(mutation: MutationStatus): ActionState {
  switch (mutation.status) {
    case 'idle':
      return { status: 'idle' };
    case 'pending':
      return { status: 'pending' };
    case 'success':
      return { status: 'success' };
    case 'error':
      return { status: 'error', reason: actionErrorReason(mutation.error) };
    default:
      return mutation.status satisfies never;
  }
}
