import { useQuery, type UseQueryResult } from '@tanstack/react-query';

import { apiClient, bodyOf } from '@/api/client';
import { meResponseSchema } from '@/api/schemas';

import { sessionQueryKeys } from './sessionQueryKeys';
import type { Me } from './sessionTypes';

async function fetchMe(): Promise<Me> {
  return meResponseSchema.parse(bodyOf(await apiClient.GET('/api/me')));
}

/** The signed-in user. It does not change during a session, so it is fetched once. */
export function useMe(): UseQueryResult<Me> {
  return useQuery({ queryKey: sessionQueryKeys.me, queryFn: fetchMe, staleTime: Infinity });
}
