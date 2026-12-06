import { z } from 'zod';

import { ApiError } from '@/api/apiError';
import { CSRF_HEADER, readCsrfToken } from '@/lib/csrf';

function isHttpUrl(url: URL): boolean {
  return url.protocol === 'http:' || url.protocol === 'https:';
}

// The redirect target ends up in `location.assign`, so anything but an http(s) URL is rejected.
const logoutResponseSchema = z.object({
  redirectUrl: z
    .string()
    .min(1)
    .transform((value) => new URL(value, document.baseURI))
    .refine(isHttpUrl),
});

/**
 * Ends the session (`POST /logout`, a Spring Security endpoint outside the OpenAPI contract) and returns
 * where the browser has to go next: the identity provider logout or the configured logout URL.
 */
export async function logout(): Promise<string> {
  const headers = new Headers({ Accept: 'application/json' });
  const token = readCsrfToken();
  if (token !== null) {
    headers.set(CSRF_HEADER, token);
  }
  const response = await fetch(new URL('logout', document.baseURI), {
    method: 'POST',
    headers,
    credentials: 'same-origin',
  });
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  const body: unknown = await response.json();
  return logoutResponseSchema.parse(body).redirectUrl.href;
}
