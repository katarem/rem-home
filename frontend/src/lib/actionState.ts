/** Why a user action (save, upload, remove…) failed, as far as the UI needs to explain it. */
export type ActionErrorReason = 'tooLarge' | 'unsupportedType' | 'unknown';

/** Progress of a user-triggered action, reported by the container that runs the mutation. */
export type ActionState =
  | { readonly status: 'idle' }
  | { readonly status: 'pending' }
  | { readonly status: 'success' }
  | { readonly status: 'error'; readonly reason: ActionErrorReason };

export const idleAction: ActionState = { status: 'idle' };
