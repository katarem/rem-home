import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query';

import { apiClient, bodyOf, multipartFile } from '@/api/client';
import { adminAppListResponseSchema, adminAppResponseSchema } from '@/api/schemas';
import { homeQueryKeys } from '@/features/home/homeQueryKeys';

import { adminAppsQueryKeys } from './adminAppsQueryKeys';
import type { AdminApp, AppRequest } from './adminAppTypes';

/** Every app change can alter the admin list and what users see on the home page. */
function useInvalidateApps(): () => Promise<void> {
  const queryClient = useQueryClient();
  return async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: adminAppsQueryKeys.all }),
      queryClient.invalidateQueries({ queryKey: homeQueryKeys.home }),
    ]);
  };
}

export function useAdminAppList(): UseQueryResult<AdminApp[]> {
  return useQuery({
    queryKey: adminAppsQueryKeys.list,
    queryFn: async () =>
      adminAppListResponseSchema.parse(bodyOf(await apiClient.GET('/api/admin/apps'))),
  });
}

export function useAdminApp(id: string): UseQueryResult<AdminApp> {
  return useQuery({
    queryKey: adminAppsQueryKeys.detail(id),
    queryFn: async () =>
      adminAppResponseSchema.parse(
        bodyOf(await apiClient.GET('/api/admin/apps/{id}', { params: { path: { id } } })),
      ),
  });
}

export function useCreateApp(): UseMutationResult<AdminApp, Error, AppRequest> {
  const invalidateApps = useInvalidateApps();
  return useMutation({
    mutationFn: async (request: AppRequest) =>
      adminAppResponseSchema.parse(
        bodyOf(await apiClient.POST('/api/admin/apps', { body: request })),
      ),
    onSuccess: invalidateApps,
  });
}

export function useUpdateApp(id: string): UseMutationResult<AdminApp, Error, AppRequest> {
  const invalidateApps = useInvalidateApps();
  return useMutation({
    mutationFn: async (request: AppRequest) =>
      adminAppResponseSchema.parse(
        bodyOf(
          await apiClient.PUT('/api/admin/apps/{id}', {
            params: { path: { id } },
            body: request,
          }),
        ),
      ),
    onSuccess: invalidateApps,
  });
}

export function useDeleteApp(): UseMutationResult<void, Error, string> {
  const invalidateApps = useInvalidateApps();
  return useMutation({
    mutationFn: async (id: string) => {
      bodyOf(await apiClient.DELETE('/api/admin/apps/{id}', { params: { path: { id } } }));
    },
    onSuccess: invalidateApps,
  });
}

/** Overrides the icon with an uploaded image (the server answers 413/415 for big or non-image files). */
export function useUploadAppIcon(id: string): UseMutationResult<AdminApp, Error, File> {
  const invalidateApps = useInvalidateApps();
  return useMutation({
    mutationFn: async (file: File) =>
      adminAppResponseSchema.parse(
        bodyOf(
          await apiClient.PUT('/api/admin/apps/{id}/icon', {
            params: { path: { id } },
            body: { file },
            bodySerializer: multipartFile,
          }),
        ),
      ),
    onSuccess: invalidateApps,
  });
}

/** Asks the server to fetch the icon again from its source; it happens in the background (202). */
export function useRefreshAppIcon(id: string): UseMutationResult<void, Error, void> {
  const invalidateApps = useInvalidateApps();
  return useMutation({
    mutationFn: async () => {
      bodyOf(
        await apiClient.POST('/api/admin/apps/{id}/icon/refresh', { params: { path: { id } } }),
      );
    },
    onSuccess: invalidateApps,
  });
}
