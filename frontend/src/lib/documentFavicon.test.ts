import { afterEach, describe, expect, it } from 'vitest';

import { setDocumentFavicon } from './documentFavicon';

function iconLinks(): HTMLLinkElement[] {
  return [...document.head.querySelectorAll<HTMLLinkElement>('link[rel="icon"]')];
}

describe('setDocumentFavicon', () => {
  afterEach(() => {
    for (const link of iconLinks()) {
      link.remove();
    }
  });

  it('creates the icon link when the document has none', () => {
    setDocumentFavicon('api/images/fav');

    expect(iconLinks()).toHaveLength(1);
    expect(iconLinks()[0]).toHaveAttribute('href', 'api/images/fav');
  });

  it('reuses the icon link declared by the page', () => {
    const link = document.createElement('link');
    link.rel = 'icon';
    link.href = 'favicon';
    document.head.append(link);

    setDocumentFavicon('api/images/fav');

    expect(iconLinks()).toEqual([link]);
    expect(link).toHaveAttribute('href', 'api/images/fav');
  });

  it('clears the tab icon with an empty data URL when there is no favicon', () => {
    setDocumentFavicon('api/images/fav');

    setDocumentFavicon(null);

    expect(iconLinks()).toHaveLength(1);
    expect(iconLinks()[0]).toHaveAttribute('href', 'data:,');
  });
});
