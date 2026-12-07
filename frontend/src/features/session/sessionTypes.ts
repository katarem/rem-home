import type { components } from '@/api/schema.gen';

/**
 * The signed-in user; `accountUrl` is the identity provider account page (`null` hides the button) and
 * `avatarUrl` the user's picture relative to the document base URL (`null` shows the initials).
 */
export type Me = components['schemas']['MeResponse'];
