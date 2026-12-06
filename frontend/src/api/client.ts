import createClient, { type Client, type Middleware } from 'openapi-fetch';

import { CSRF_HEADER, needsCsrfToken, readCsrfToken } from '@/lib/csrf';

import { ApiError } from './apiError';
import type { paths } from './schema.gen';

/** The SPA has no login page: loading the app again lets the server (or the proxy) start the login. */
export function redirectToLogin(): void {
  window.location.assign(document.baseURI);
}

const csrfMiddleware: Middleware = {
  onRequest({ request }) {
    const token = readCsrfToken();
    if (token !== null && needsCsrfToken(request.method)) {
      request.headers.set(CSRF_HEADER, token);
    }
    return request;
  },
};

const unauthorizedMiddleware: Middleware = {
  onResponse({ response }) {
    if (response.status === 401) {
      redirectToLogin();
    }
    return response;
  },
};

/**
 * Creates the typed API client. Paths are resolved against the document base URL (`<base href>`), so
 * `/api/home` becomes `<sub-path>/api/home` when the app is served under a sub-path.
 */
export function createApiClient(baseUri: string = document.baseURI): Client<paths> {
  const client = createClient<paths>({
    baseUrl: new URL('.', baseUri).href,
    credentials: 'same-origin',
    // Looked up on every call (not captured once) so fetch instrumentation such as MSW applies.
    fetch: (request) => globalThis.fetch(request),
  });
  client.use(csrfMiddleware, unauthorizedMiddleware);
  return client;
}

export const apiClient = createApiClient();

type ApiResult = { readonly data?: unknown; readonly response: Response };

/** Throws an `ApiError` for non-2xx responses and returns the body otherwise. */
export function bodyOf(result: ApiResult): unknown {
  if (!result.response.ok) {
    throw new ApiError(result.response.status);
  }
  return result.data;
}

/**
 * Serializes `{ file }` bodies as `multipart/form-data` (the browser adds the boundary). The contract marks
 * upload bodies as optional, hence the `undefined` case, although openapi-fetch never serializes a missing body.
 */
export function multipartFile(body: { readonly file: Blob } | undefined): FormData | undefined {
  if (body === undefined) {
    return undefined;
  }
  const form = new FormData();
  form.append('file', body.file);
  return form;
}
