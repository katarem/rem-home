import { describe, expect, it } from 'vitest';

import { ApiError } from './apiError';
import { mutationActionState } from './mutationActionState';

describe('mutationActionState', () => {
  it('maps the mutation lifecycle', () => {
    expect(mutationActionState({ status: 'idle', error: null })).toEqual({ status: 'idle' });
    expect(mutationActionState({ status: 'pending', error: null })).toEqual({ status: 'pending' });
    expect(mutationActionState({ status: 'success', error: null })).toEqual({ status: 'success' });
  });

  it.each([
    [413, 'tooLarge'],
    [415, 'unsupportedType'],
    [400, 'unknown'],
    [500, 'unknown'],
  ] as const)('maps HTTP %i to the %s reason', (status, reason) => {
    expect(mutationActionState({ status: 'error', error: new ApiError(status) })).toEqual({
      status: 'error',
      reason,
    });
  });

  it('maps network failures to the unknown reason', () => {
    expect(mutationActionState({ status: 'error', error: new TypeError('fetch failed') })).toEqual({
      status: 'error',
      reason: 'unknown',
    });
  });
});
