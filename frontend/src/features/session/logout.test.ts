import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { isApiError } from '@/api/apiError';
import { server } from '@/test/server';

import { logout } from './logout';

describe('logout', () => {
  it('posts to the logout endpoint under the base URL and returns the absolute redirect URL', async () => {
    let requestUrl = '';
    server.use(
      http.post('*/logout', ({ request }) => {
        requestUrl = request.url;
        return HttpResponse.json({ redirectUrl: '/' });
      }),
    );

    await expect(logout()).resolves.toBe(new URL('/', document.baseURI).href);
    expect(requestUrl).toBe(new URL('logout', document.baseURI).href);
  });

  it('rejects redirect URLs that are not http(s)', async () => {
    server.use(
      http.post('*/logout', () => HttpResponse.json({ redirectUrl: 'javascript:alert(1)' })),
    );

    await expect(logout()).rejects.toThrow();
  });

  it('fails with the HTTP status when the server rejects the request', async () => {
    server.use(http.post('*/logout', () => new HttpResponse(null, { status: 403 })));

    await expect(logout()).rejects.toSatisfy((error) => isApiError(error, 403));
  });
});
