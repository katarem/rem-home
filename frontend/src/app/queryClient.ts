import { QueryClient } from '@tanstack/react-query';

import { ApiError } from '@/api/apiError';

const MAX_RETRIES = 2;

/** Only network failures and server errors can succeed on a retry; client errors (4xx) cannot. */
function shouldRetry(failureCount: number, error: unknown): boolean {
  const isTransient = error instanceof ApiError ? error.status >= 500 : error instanceof TypeError;
  return isTransient && failureCount < MAX_RETRIES;
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: shouldRetry },
    },
  });
}
