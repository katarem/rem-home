import { z } from 'zod';

import type { components } from './schema.gen';

// Runtime validation of the API responses. Each schema `satisfies` the type generated from the OpenAPI
// contract, so a contract change that the UI does not handle yet fails the type-check.

type Schemas = components['schemas'];

export type IconMode = Schemas['AppIconResponse']['mode'];

export const iconModes = [
  'AUTO',
  'DASHBOARD_ICON',
  'URL',
  'UPLOAD',
] as const satisfies readonly IconMode[];

export const meResponseSchema = z.object({
  username: z.string(),
  displayName: z.string(),
  email: z.string().nullable(),
  groups: z.array(z.string()),
  admin: z.boolean(),
  accountUrl: z.string().nullable(),
  avatarUrl: z.string().nullable(),
}) satisfies z.ZodType<Schemas['MeResponse']>;

const homeAppResponseSchema = z.object({
  id: z.string(),
  name: z.string(),
  url: z.string(),
  description: z.string(),
  openInNewTab: z.boolean(),
  iconUrl: z.string().nullable(),
}) satisfies z.ZodType<Schemas['HomeAppResponse']>;

export const homeResponseSchema = z.object({
  welcomeMessage: z.string(),
  wallpaperUrl: z.string().nullable(),
  apps: z.array(homeAppResponseSchema),
}) satisfies z.ZodType<Schemas['HomeResponse']>;

const appIconResponseSchema = z.object({
  mode: z.enum(iconModes),
  ref: z.string().nullable(),
  imageUrl: z.string().nullable(),
  updatedAt: z.string().nullable(),
}) satisfies z.ZodType<Schemas['AppIconResponse']>;

export const adminAppResponseSchema = z.object({
  id: z.string(),
  name: z.string(),
  url: z.string(),
  description: z.string(),
  requiredGroups: z.array(z.string()),
  sortOrder: z.number().int(),
  openInNewTab: z.boolean(),
  icon: appIconResponseSchema,
}) satisfies z.ZodType<Schemas['AdminAppResponse']>;

export const adminAppListResponseSchema = z.array(adminAppResponseSchema);

export const settingsResponseSchema = z.object({
  welcomeMessage: z.string(),
  wallpaperUrl: z.string().nullable(),
  faviconUrl: z.string().nullable(),
}) satisfies z.ZodType<Schemas['SettingsResponse']>;
