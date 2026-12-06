import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query';

import { apiClient, bodyOf, multipartFile } from '@/api/client';
import { settingsResponseSchema } from '@/api/schemas';
import { homeQueryKeys } from '@/features/home/homeQueryKeys';

import { adminSettingsQueryKeys } from './adminSettingsQueryKeys';
import type { Settings } from './settingsTypes';

/** The welcome message and the wallpaper are part of the home page too. */
function useInvalidateSettings(): () => Promise<void> {
  const queryClient = useQueryClient();
  return async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: adminSettingsQueryKeys.settings }),
      queryClient.invalidateQueries({ queryKey: homeQueryKeys.home }),
    ]);
  };
}

export function useAdminSettings(): UseQueryResult<Settings> {
  return useQuery({
    queryKey: adminSettingsQueryKeys.settings,
    queryFn: async () =>
      settingsResponseSchema.parse(bodyOf(await apiClient.GET('/api/admin/settings'))),
  });
}

export function useUpdateWelcomeMessage(): UseMutationResult<Settings, Error, string> {
  const invalidateSettings = useInvalidateSettings();
  return useMutation({
    mutationFn: async (welcomeMessage: string) =>
      settingsResponseSchema.parse(
        bodyOf(await apiClient.PUT('/api/admin/settings', { body: { welcomeMessage } })),
      ),
    onSuccess: invalidateSettings,
  });
}

/** Replaces the wallpaper (the server answers 413/415 for big or non-image files). */
export function useUploadWallpaper(): UseMutationResult<Settings, Error, File> {
  const invalidateSettings = useInvalidateSettings();
  return useMutation({
    mutationFn: async (file: File) =>
      settingsResponseSchema.parse(
        bodyOf(
          await apiClient.PUT('/api/admin/settings/wallpaper', {
            body: { file },
            bodySerializer: multipartFile,
          }),
        ),
      ),
    onSuccess: invalidateSettings,
  });
}

export function useRemoveWallpaper(): UseMutationResult<void, Error, void> {
  const invalidateSettings = useInvalidateSettings();
  return useMutation({
    mutationFn: async () => {
      bodyOf(await apiClient.DELETE('/api/admin/settings/wallpaper'));
    },
    onSuccess: invalidateSettings,
  });
}
