/** Empty data URL: makes the browser drop the current tab icon (allowed by the CSP `img-src data:`). */
export const NO_FAVICON_HREF = 'data:,';

/**
 * Points the tab icon at `url` right away, without a reload. `index.html` declares
 * `<link rel="icon" href="favicon">`; after an upload the immutable image URL forces the browser to load
 * the new icon, and `null` clears it.
 */
export function setDocumentFavicon(url: string | null): void {
  let link = document.head.querySelector<HTMLLinkElement>('link[rel="icon"]');
  if (link === null) {
    link = document.createElement('link');
    link.rel = 'icon';
    document.head.append(link);
  }
  link.setAttribute('href', url ?? NO_FAVICON_HREF);
}
