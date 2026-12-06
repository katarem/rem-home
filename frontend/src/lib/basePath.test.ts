import { afterEach, describe, expect, it } from 'vitest';

import { getRouterBasename } from './basePath';

describe('getRouterBasename', () => {
  afterEach(() => {
    document.head.querySelectorAll('base').forEach((base) => {
      base.remove();
    });
  });

  it('returns "/" when the app is served from the root', () => {
    expect(getRouterBasename('http://localhost:8080/')).toBe('/');
  });

  it('returns the sub-path without the trailing slash', () => {
    expect(getRouterBasename('https://example.com/home/')).toBe('/home');
  });

  it('keeps nested sub-paths', () => {
    expect(getRouterBasename('https://example.com/apps/home/')).toBe('/apps/home');
  });

  it('ignores query string and fragment', () => {
    expect(getRouterBasename('https://example.com/home/?a=1#top')).toBe('/home');
  });

  it('reads the sub-path from the <base href> of the document by default', () => {
    const base = document.createElement('base');
    base.href = '/home/';
    document.head.append(base);

    expect(getRouterBasename()).toBe('/home');
  });

  it('returns "/" by default when the base points to the root', () => {
    const base = document.createElement('base');
    base.href = '/';
    document.head.append(base);

    expect(getRouterBasename()).toBe('/');
  });
});
