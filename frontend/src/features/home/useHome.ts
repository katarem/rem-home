import { useQuery, type UseQueryResult } from '@tanstack/react-query';

import { apiClient, bodyOf } from '@/api/client';
import { homeResponseSchema } from '@/api/schemas';

import { homeQueryKeys } from './homeQueryKeys';
import type { Home } from './homeTypes';

async function fetchHome(): Promise<Home> {
  return homeResponseSchema.parse(bodyOf(await apiClient.GET('/api/home')));
}

/** Welcome message, wallpaper and the apps the server allows for the current user. */
export function useHome(): UseQueryResult<Home> {
  return useQuery({ queryKey: homeQueryKeys.home, queryFn: fetchHome });
}
