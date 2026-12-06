import type { components } from '@/api/schema.gen';

// Image URLs are relative without a leading slash so they resolve against <base href>.

export type HomeApp = components['schemas']['HomeAppResponse'];

/** `welcomeMessage` is empty when the administrator has not set one (localized default greeting). */
export type Home = components['schemas']['HomeResponse'];
