import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { alice, apiPath, getMe, problem } from '@/test/api';
import { setCsrfCookie, stubLocationAssign } from '@/test/render';
import { server } from '@/test/server';

import { bodyOf, createApiClient } from './client';

const SUB_PATH_BASE = 'http://localhost:3000/home/';

describe('createApiClient', () => {
  it('resolves API paths against the base URL, so the app works under a sub-path', async () => {
    let requestUrl = '';
    server.use(
      getMe(({ request }) => {
        requestUrl = request.url;
        return HttpResponse.json(alice);
      }),
    );

    const result = await createApiClient(SUB_PATH_BASE).GET('/api/me');

    expect(requestUrl).toBe('http://localhost:3000/home/api/me');
    expect(bodyOf(result)).toEqual(alice);
  });

  it('sends the CSRF token on state-changing requests only', async () => {
    setCsrfCookie('csrf-123');
    const tokens: Record<string, string | null> = {};
    server.use(
      http.get(apiPath('/api/admin/settings'), ({ request }) => {
        tokens.GET = request.headers.get('X-XSRF-TOKEN');
        return HttpResponse.json({ welcomeMessage: '', wallpaperUrl: null });
      }),
      http.put(apiPath('/api/admin/settings'), ({ request }) => {
        tokens.PUT = request.headers.get('X-XSRF-TOKEN');
        return HttpResponse.json({ welcomeMessage: 'Hi', wallpaperUrl: null });
      }),
    );
    const client = createApiClient(SUB_PATH_BASE);

    await client.GET('/api/admin/settings');
    await client.PUT('/api/admin/settings', { body: { welcomeMessage: 'Hi' } });

    expect(tokens).toEqual({ GET: null, PUT: 'csrf-123' });
  });

  it('reloads the app from its base URL to sign in again when the session has expired (401)', async () => {
    const assign = stubLocationAssign();
    server.use(getMe(() => problem(401)));

    const result = await createApiClient().GET('/api/me');

    expect(assign).toHaveBeenCalledExactlyOnceWith(document.baseURI);
    expect(() => bodyOf(result)).toThrow('HTTP 401');
  });

  it('does not reload the app for other errors', async () => {
    const assign = stubLocationAssign();
    server.use(getMe(() => problem(403)));

    await createApiClient().GET('/api/me');

    expect(assign).not.toHaveBeenCalled();
  });
});
