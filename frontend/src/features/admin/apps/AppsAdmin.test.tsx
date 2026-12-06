import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';
import {
  anAdminApp,
  apiPath,
  appFromRequest,
  bob,
  getApp,
  getMe,
  listApps,
  problem,
  type AdminAppResponse,
  type AppRequest,
} from '@/test/api';
import { renderRoute, setCsrfCookie } from '@/test/render';
import { server } from '@/test/server';

const jellyfin = anAdminApp({
  id: '0193a1b2-0000-7000-8000-000000000001',
  name: 'Jellyfin',
  url: 'https://jellyfin.example.com',
  requiredGroups: ['jellyfin_user'],
  sortOrder: 2,
  openInNewTab: true,
});
const wiki = anAdminApp({
  id: '0193a1b2-0000-7000-8000-000000000002',
  name: 'Wiki',
  url: 'https://wiki.example.com',
  requiredGroups: [],
  openInNewTab: false,
});

/** In-memory catalog behind the admin endpoints, so lists reflect earlier mutations. */
function serveCatalog(initialApps: AdminAppResponse[]) {
  const apps = new Map(initialApps.map((app) => [app.id, app]));
  const requests: { method: string; body: unknown }[] = [];
  server.use(
    getMe(bob),
    listApps(() => HttpResponse.json([...apps.values()])),
    getApp(({ params }) => {
      const app = apps.get(String(params.id));
      return app === undefined ? problem(404) : HttpResponse.json(app);
    }),
    http.post<never, AppRequest>(apiPath('/api/admin/apps'), async ({ request }) => {
      const body = await request.json();
      requests.push({ method: 'POST', body });
      const created = appFromRequest('0193a1b2-0000-7000-8000-0000000000aa', body);
      apps.set(created.id, created);
      return HttpResponse.json(created, { status: 201 });
    }),
    http.put<{ id: string }, AppRequest>(
      apiPath('/api/admin/apps/{id}'),
      async ({ request, params }) => {
        const current = apps.get(params.id);
        if (current === undefined) {
          return problem(404);
        }
        const body = await request.json();
        requests.push({ method: 'PUT', body });
        const updated = appFromRequest(params.id, body, current);
        apps.set(updated.id, updated);
        return HttpResponse.json(updated);
      },
    ),
    http.delete(apiPath('/api/admin/apps/{id}'), ({ params }) => {
      requests.push({ method: 'DELETE', body: params.id });
      apps.delete(String(params.id));
      return new HttpResponse(null, { status: 204 });
    }),
  );
  return { requests };
}

function pngFile(name = 'icon.png'): File {
  return new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], name, { type: 'image/png' });
}

describe('Apps administration', () => {
  describe('list', () => {
    it('lists every app with who can see it and how it opens', async () => {
      serveCatalog([jellyfin, wiki]);
      renderRoute('/admin/apps');

      const list = await screen.findByRole('list', { name: 'Applications' });
      const items = within(list).getAllByRole('listitem');
      expect(items).toHaveLength(2);
      expect(items[0]).toHaveTextContent('Jellyfin');
      expect(items[0]).toHaveTextContent('Groups: jellyfin_user · Opens in a new tab · Order 2');
      expect(items[1]).toHaveTextContent(
        'Visible to every signed-in user · Opens in the same tab · Order 0',
      );
      expect(screen.getByRole('link', { name: 'Edit Jellyfin' })).toHaveAttribute(
        'href',
        `/admin/apps/${jellyfin.id}`,
      );
    });

    it('invites to add the first app when there is none', async () => {
      serveCatalog([]);
      renderRoute('/admin/apps');

      expect(
        await screen.findByText('There are no applications yet. Add the first one.'),
      ).toBeInTheDocument();
    });

    it('shows an error with retry when the apps cannot be loaded', async () => {
      server.use(
        getMe(bob),
        listApps(() => problem(500)),
      );
      renderRoute('/admin/apps');

      expect(await screen.findByRole('alert')).toHaveTextContent(
        'The applications could not be loaded.',
      );
      expect(screen.getByRole('button', { name: 'Retry' })).toBeInTheDocument();
    });
  });

  it('creates an app with the CSRF token and shows it in the list', async () => {
    setCsrfCookie('csrf-123');
    const { requests } = serveCatalog([wiki]);
    let csrfHeader: string | null = null;
    server.events.on('request:start', ({ request }) => {
      if (request.method === 'POST') {
        csrfHeader = request.headers.get('X-XSRF-TOKEN');
      }
    });
    const { user, router } = renderRoute('/admin/apps');

    await user.click(await screen.findByRole('link', { name: 'Add application' }));
    expect(await screen.findByRole('heading', { name: 'New application' })).toBeInTheDocument();
    await user.type(screen.getByLabelText('Name'), 'Jellyfin');
    await user.type(screen.getByLabelText('URL'), 'https://jellyfin.example.com');
    await user.type(screen.getByLabelText('Required groups'), 'jellyfin_user, family');
    await user.click(screen.getByRole('checkbox', { name: 'Open in new tab' }));
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(await screen.findByRole('heading', { name: 'Applications' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/admin/apps');
    expect(await screen.findByText('Jellyfin')).toBeInTheDocument();
    expect(requests).toEqual([
      {
        method: 'POST',
        body: {
          name: 'Jellyfin',
          url: 'https://jellyfin.example.com',
          description: '',
          requiredGroups: ['jellyfin_user', 'family'],
          sortOrder: 0,
          openInNewTab: true,
          iconMode: 'AUTO',
          iconRef: null,
        },
      },
    ]);
    expect(csrfHeader).toBe('csrf-123');
    server.events.removeAllListeners();
  });

  it('edits an app and confirms the save', async () => {
    const { requests } = serveCatalog([jellyfin]);
    const { user } = renderRoute(`/admin/apps/${jellyfin.id}`);

    const name = await screen.findByLabelText('Name');
    expect(name).toHaveValue('Jellyfin');
    expect(screen.getByRole('checkbox', { name: 'Open in new tab' })).toBeChecked();
    await user.clear(name);
    await user.type(name, 'Jellyfin TV');
    await user.click(screen.getByRole('checkbox', { name: 'Open in new tab' }));
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(await screen.findByText('Application saved.')).toBeInTheDocument();
    expect(await screen.findByRole('heading', { name: 'Edit Jellyfin TV' })).toBeInTheDocument();
    expect(requests).toEqual([
      {
        method: 'PUT',
        body: expect.objectContaining({ name: 'Jellyfin TV', openInNewTab: false }) as unknown,
      },
    ]);
  });

  it.each([
    ['DASHBOARD_ICON', 'dashboard-icons name', 'jellyfin'],
    ['URL', 'Image URL', 'https://cdn.example.com/jellyfin.png'],
  ])('overrides the icon source with %s', async (iconMode, label, iconRef) => {
    const { requests } = serveCatalog([jellyfin]);
    const { user } = renderRoute(`/admin/apps/${jellyfin.id}`);

    await user.selectOptions(await screen.findByLabelText('Icon source'), iconMode);
    await user.type(screen.getByLabelText(label), iconRef);
    await user.click(screen.getByRole('button', { name: 'Save application' }));

    expect(await screen.findByText('Application saved.')).toBeInTheDocument();
    expect(requests).toEqual([
      { method: 'PUT', body: expect.objectContaining({ iconMode, iconRef }) as unknown },
    ]);
  });

  it('deletes an app after confirmation', async () => {
    const { requests } = serveCatalog([jellyfin, wiki]);
    const { user } = renderRoute('/admin/apps');

    await user.click(await screen.findByRole('button', { name: 'Delete Jellyfin' }));
    const dialog = screen.getByRole('dialog', { name: 'Delete Jellyfin?' });
    await user.click(within(dialog).getByRole('button', { name: 'Delete application' }));

    expect(await screen.findByText('Application deleted.')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.queryByText('Jellyfin')).not.toBeInTheDocument();
    expect(screen.getByText('Wiki')).toBeInTheDocument();
    expect(requests).toEqual([{ method: 'DELETE', body: jellyfin.id }]);
  });

  it('keeps the app when the deletion is cancelled', async () => {
    const { requests } = serveCatalog([jellyfin]);
    const { user } = renderRoute('/admin/apps');

    await user.click(await screen.findByRole('button', { name: 'Delete Jellyfin' }));
    await user.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByText('Jellyfin')).toBeInTheDocument();
    expect(requests).toEqual([]);
  });

  describe('icon', () => {
    it('uploads an image that replaces the icon', async () => {
      serveCatalog([jellyfin]);
      let uploaded = '';
      server.use(
        http.put(apiPath('/api/admin/apps/{id}/icon'), async ({ request }) => {
          const file = (await request.formData()).get('file');
          uploaded = file instanceof File ? `${file.name} (${file.type})` : String(file);
          return HttpResponse.json({
            ...jellyfin,
            icon: {
              mode: 'UPLOAD',
              ref: null,
              imageUrl: 'api/images/0193a1b2-0000-7000-8000-0000000000bb',
              updatedAt: '2026-12-06T10:00:00Z',
            },
          } satisfies AdminAppResponse);
        }),
      );
      const { user } = renderRoute(`/admin/apps/${jellyfin.id}`);

      await user.upload(await screen.findByLabelText('Upload an image'), pngFile());
      await user.click(screen.getByRole('button', { name: 'Upload icon' }));

      expect(await screen.findByText('Icon uploaded.')).toBeInTheDocument();
      expect(uploaded).toBe('icon.png (image/png)');
    });

    it.each([
      [413, 'The image is larger than 1 MB.'],
      [415, 'This file type is not supported.'],
    ])('explains why the server rejected the upload (HTTP %i)', async (status, message) => {
      serveCatalog([jellyfin]);
      server.use(http.put(apiPath('/api/admin/apps/{id}/icon'), () => problem(status)));
      const { user } = renderRoute(`/admin/apps/${jellyfin.id}`);

      await user.upload(await screen.findByLabelText('Upload an image'), pngFile());
      await user.click(screen.getByRole('button', { name: 'Upload icon' }));

      expect(await screen.findByRole('alert')).toHaveTextContent(message);
    });

    it('asks the server to refresh the icon from its source', async () => {
      serveCatalog([jellyfin]);
      let refreshed = false;
      server.use(
        http.post(apiPath('/api/admin/apps/{id}/icon/refresh'), () => {
          refreshed = true;
          return new HttpResponse(null, { status: 202 });
        }),
      );
      const { user } = renderRoute(`/admin/apps/${jellyfin.id}`);

      await user.click(await screen.findByRole('button', { name: 'Refresh icon' }));

      expect(
        await screen.findByText('Icon refresh requested. It will be updated in a few seconds.'),
      ).toBeInTheDocument();
      expect(refreshed).toBe(true);
    });
  });

  it('explains that an app does not exist (404)', async () => {
    serveCatalog([]);
    renderRoute('/admin/apps/0193a1b2-0000-7000-8000-0000000000ff');

    expect(
      await screen.findByText('This application does not exist. It may have been deleted.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Back to applications' })).toHaveAttribute(
      'href',
      '/admin/apps',
    );
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    serveCatalog([jellyfin]);
    renderRoute('/admin/apps');

    expect(await screen.findByRole('heading', { name: 'Aplicaciones' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Añadir aplicación' })).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: 'Eliminar Jellyfin' })).toBeInTheDocument();
  });
});
