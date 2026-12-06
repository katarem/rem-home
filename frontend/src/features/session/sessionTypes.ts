import type { components } from '@/api/schema.gen';

/** The signed-in user; `accountUrl` is the identity provider account page (`null` hides the button). */
export type Me = components['schemas']['MeResponse'];
