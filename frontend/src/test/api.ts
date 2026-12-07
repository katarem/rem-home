import { http, HttpResponse, type HttpResponseResolver, type RequestHandler } from 'msw';

import type { components, paths } from '@/api/schema.gen';

// Typed fixtures and MSW handlers for the REST contract (src/api/schema.gen.ts).

type Schemas = components['schemas'];
export type MeResponse = Schemas['MeResponse'];
export type HomeResponse = Schemas['HomeResponse'];
export type HomeAppResponse = Schemas['HomeAppResponse'];
export type AdminAppResponse = Schemas['AdminAppResponse'];
export type SettingsResponse = Schemas['SettingsResponse'];
export type AppRequest = Schemas['AppRequest'];
export type SettingsRequest = Schemas['SettingsRequest'];

/** MSW pattern of a contract path on any origin and sub-path: `/api/admin/apps/{id}` → `*\/api/admin/apps/:id`. */
export function apiPath(path: keyof paths): string {
  return `*${path.replace(/\{(\w+)\}/g, ':$1')}`;
}

export const alice: MeResponse = {
  username: 'alice',
  displayName: 'Alice',
  email: 'alice@example.com',
  groups: ['jellyfin_user'],
  admin: false,
  accountUrl: null,
  avatarUrl: null,
};

export const bob: MeResponse = {
  username: 'bob',
  displayName: 'Bob',
  email: null,
  groups: ['rem_home_admin'],
  admin: true,
  accountUrl: 'https://auth.example.com/settings',
  avatarUrl: null,
};

export function aHomeApp(overrides: Partial<HomeAppResponse> = {}): HomeAppResponse {
  return {
    id: '0193a1b2-0000-7000-8000-000000000001',
    name: 'Public',
    url: 'https://public.example.com',
    description: '',
    openInNewTab: false,
    iconUrl: null,
    ...overrides,
  };
}

export function anAdminApp(overrides: Partial<AdminAppResponse> = {}): AdminAppResponse {
  return {
    id: '0193a1b2-0000-7000-8000-000000000001',
    name: 'Jellyfin',
    url: 'https://jellyfin.example.com',
    description: 'Movies',
    requiredGroups: ['jellyfin_user'],
    sortOrder: 0,
    openInNewTab: false,
    icon: { mode: 'AUTO', ref: null, imageUrl: null, updatedAt: null },
    ...overrides,
  };
}

/** What the server stores for an `AppRequest` (defaults applied, icon source taken from the request). */
export function appFromRequest(
  id: string,
  request: AppRequest,
  current: AdminAppResponse = anAdminApp(),
): AdminAppResponse {
  return {
    id,
    name: request.name,
    url: request.url,
    description: request.description ?? '',
    requiredGroups: request.requiredGroups ?? [],
    sortOrder: request.sortOrder ?? 0,
    openInNewTab: request.openInNewTab ?? false,
    icon: { ...current.icon, mode: request.iconMode, ref: request.iconRef ?? null },
  };
}

/** RFC 9457 problem response, as the server sends for every error. */
export function problem(status: number): Response {
  return HttpResponse.json<Schemas['ProblemDetail']>(
    { type: 'about:blank', title: 'Error', status },
    { status, headers: { 'Content-Type': 'application/problem+json' } },
  );
}

export function getMe(me: MeResponse | HttpResponseResolver): RequestHandler {
  return http.get(apiPath('/api/me'), typeof me === 'function' ? me : () => HttpResponse.json(me));
}

export function getHome(home: HomeResponse | HttpResponseResolver): RequestHandler {
  return http.get(
    apiPath('/api/home'),
    typeof home === 'function' ? home : () => HttpResponse.json(home),
  );
}

export function listApps(apps: AdminAppResponse[] | HttpResponseResolver): RequestHandler {
  return http.get(
    apiPath('/api/admin/apps'),
    typeof apps === 'function' ? apps : () => HttpResponse.json(apps),
  );
}

export function getApp(app: AdminAppResponse | HttpResponseResolver): RequestHandler {
  return http.get(
    apiPath('/api/admin/apps/{id}'),
    typeof app === 'function' ? app : () => HttpResponse.json(app),
  );
}

export function getSettings(settings: SettingsResponse | HttpResponseResolver): RequestHandler {
  return http.get(
    apiPath('/api/admin/settings'),
    typeof settings === 'function' ? settings : () => HttpResponse.json(settings),
  );
}
