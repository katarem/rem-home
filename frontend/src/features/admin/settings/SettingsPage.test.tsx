import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';
import {
  apiPath,
  bob,
  getMe,
  getSettings,
  problem,
  type SettingsRequest,
  type SettingsResponse,
} from '@/test/api';
import { renderRoute } from '@/test/render';
import { server } from '@/test/server';

const WALLPAPER_URL = 'api/images/0193a1b2-0000-7000-8000-0000000000ff';

/** In-memory settings behind the admin endpoints. */
function serveSettings(initial: SettingsResponse) {
  let settings = initial;
  const requests: { method: string; body: unknown }[] = [];
  server.use(
    getMe(bob),
    getSettings(() => HttpResponse.json(settings)),
    http.put<never, SettingsRequest>(apiPath('/api/admin/settings'), async ({ request }) => {
      const body = await request.json();
      requests.push({ method: 'PUT', body });
      settings = { ...settings, welcomeMessage: body.welcomeMessage };
      return HttpResponse.json(settings);
    }),
    http.put(apiPath('/api/admin/settings/wallpaper'), async ({ request }) => {
      const file = (await request.formData()).get('file');
      requests.push({
        method: 'PUT wallpaper',
        body: file instanceof File ? `${file.name} (${file.type})` : file,
      });
      settings = { ...settings, wallpaperUrl: WALLPAPER_URL };
      return HttpResponse.json(settings);
    }),
    http.delete(apiPath('/api/admin/settings/wallpaper'), () => {
      requests.push({ method: 'DELETE wallpaper', body: null });
      settings = { ...settings, wallpaperUrl: null };
      return new HttpResponse(null, { status: 204 });
    }),
  );
  return { requests };
}

function jpegFile(): File {
  return new File([new Uint8Array([0xff, 0xd8, 0xff])], 'mountains.jpg', { type: 'image/jpeg' });
}

describe('SettingsPage', () => {
  it('shows the current welcome message and wallpaper', async () => {
    serveSettings({ welcomeMessage: 'Hello {name}', wallpaperUrl: WALLPAPER_URL });
    renderRoute('/admin/settings');

    expect(await screen.findByLabelText('Message')).toHaveValue('Hello {name}');
    expect(screen.getByRole('img', { name: 'Current wallpaper' })).toHaveAttribute(
      'src',
      WALLPAPER_URL,
    );
  });

  it('saves the welcome message', async () => {
    const { requests } = serveSettings({ welcomeMessage: '', wallpaperUrl: null });
    const { user } = renderRoute('/admin/settings');

    // "{{" types a literal "{" with user-event.
    await user.type(await screen.findByLabelText('Message'), 'Welcome, {{name}!');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect(await screen.findByText('Welcome message saved.')).toBeInTheDocument();
    expect(requests).toEqual([{ method: 'PUT', body: { welcomeMessage: 'Welcome, {name}!' } }]);
  });

  it('uploads a wallpaper and shows it', async () => {
    const { requests } = serveSettings({ welcomeMessage: '', wallpaperUrl: null });
    const { user } = renderRoute('/admin/settings');

    expect(
      await screen.findByText('No wallpaper: the default background is used.'),
    ).toBeInTheDocument();
    await user.upload(screen.getByLabelText('Upload an image'), jpegFile());
    await user.click(screen.getByRole('button', { name: 'Upload wallpaper' }));

    expect(await screen.findByText('Wallpaper uploaded.')).toBeInTheDocument();
    expect(await screen.findByRole('img', { name: 'Current wallpaper' })).toHaveAttribute(
      'src',
      WALLPAPER_URL,
    );
    expect(requests).toEqual([{ method: 'PUT wallpaper', body: 'mountains.jpg (image/jpeg)' }]);
  });

  it.each([
    [413, 'The image is larger than 10 MB.'],
    [415, 'This file type is not supported.'],
  ])('explains why the server rejected the wallpaper (HTTP %i)', async (status, message) => {
    serveSettings({ welcomeMessage: '', wallpaperUrl: null });
    server.use(http.put(apiPath('/api/admin/settings/wallpaper'), () => problem(status)));
    const { user } = renderRoute('/admin/settings');

    await user.upload(await screen.findByLabelText('Upload an image'), jpegFile());
    await user.click(screen.getByRole('button', { name: 'Upload wallpaper' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(message);
  });

  it('removes the wallpaper', async () => {
    const { requests } = serveSettings({ welcomeMessage: '', wallpaperUrl: WALLPAPER_URL });
    const { user } = renderRoute('/admin/settings');

    await user.click(await screen.findByRole('button', { name: 'Remove wallpaper' }));

    expect(await screen.findByText('Wallpaper removed.')).toBeInTheDocument();
    expect(
      await screen.findByText('No wallpaper: the default background is used.'),
    ).toBeInTheDocument();
    expect(requests).toEqual([{ method: 'DELETE wallpaper', body: null }]);
  });

  it('shows an error with retry when the settings cannot be loaded', async () => {
    server.use(
      getMe(bob),
      getSettings(() => problem(500)),
    );
    renderRoute('/admin/settings');

    expect(await screen.findByRole('alert')).toHaveTextContent('The settings could not be loaded.');
    expect(screen.getByRole('button', { name: 'Retry' })).toBeInTheDocument();
  });

  it('shows a generic error when saving fails', async () => {
    serveSettings({ welcomeMessage: '', wallpaperUrl: null });
    server.use(http.put(apiPath('/api/admin/settings'), () => problem(500)));
    const { user } = renderRoute('/admin/settings');

    await user.type(await screen.findByLabelText('Message'), 'Hi');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Something went wrong. Please try again.',
    );
  });

  it('is translated to Spanish', async () => {
    await i18n.changeLanguage('es');
    serveSettings({ welcomeMessage: '', wallpaperUrl: WALLPAPER_URL });
    renderRoute('/admin/settings');

    expect(await screen.findByRole('heading', { name: 'Ajustes', level: 1 })).toBeInTheDocument();
    expect(
      await screen.findByRole('button', { name: 'Quitar fondo de pantalla' }),
    ).toBeInTheDocument();
  });
});
