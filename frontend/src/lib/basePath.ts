/**
 * Returns the router basename for the app: the path of the document base URL without the trailing slash,
 * or "/" when the app is served from the root.
 *
 * The server writes the servlet context path into `<base href>`, so `document.baseURI` already carries the
 * sub-path the app is mounted on (for example `https://example.com/home/` gives `/home`).
 */
export function getRouterBasename(baseUri: string = document.baseURI): string {
  const { pathname } = new URL(baseUri);
  const withoutTrailingSlash = pathname.replace(/\/+$/, '');
  return withoutTrailingSlash === '' ? '/' : withoutTrailingSlash;
}
