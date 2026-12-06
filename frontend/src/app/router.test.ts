import { afterEach, describe, expect, it } from 'vitest';

import { createAppRouter } from './router';

describe('createAppRouter', () => {
  afterEach(() => {
    document.head.querySelectorAll('base').forEach((base) => {
      base.remove();
    });
    window.history.replaceState(null, '', '/');
  });

  it('mounts the routes on the sub-path of <base href>', () => {
    const base = document.createElement('base');
    base.href = '/home/';
    document.head.append(base);
    window.history.replaceState(null, '', '/home/admin/settings');

    const router = createAppRouter();

    expect(router.basename).toBe('/home');
    expect(router.state.matches.map((match) => match.route.path)).toEqual([
      '/',
      'admin',
      'settings',
    ]);
    router.dispose();
  });
});
