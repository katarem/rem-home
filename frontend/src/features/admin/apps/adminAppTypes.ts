import type { components } from '@/api/schema.gen';

export { iconModes, type IconMode } from '@/api/schemas';

/** `ref` is the dashboard-icons name or image URL (`null` for AUTO and UPLOAD). */
export type AdminAppIcon = components['schemas']['AppIconResponse'];

export type AdminApp = components['schemas']['AdminAppResponse'];

export type AppRequest = components['schemas']['AppRequest'];
