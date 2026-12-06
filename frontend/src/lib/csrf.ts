/** Cookie where the server publishes the CSRF token (Spring Security `csrf.spa()`). */
const CSRF_COOKIE = 'XSRF-TOKEN';

/** Header the server expects the token in on every state-changing request. */
export const CSRF_HEADER = 'X-XSRF-TOKEN';

const SAFE_METHODS: ReadonlySet<string> = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE']);

/** Returns the CSRF token from the cookies, or `null` before the server has issued one. */
export function readCsrfToken(cookies: string = document.cookie): string | null {
  for (const cookie of cookies.split(';')) {
    const separator = cookie.indexOf('=');
    if (separator !== -1 && cookie.slice(0, separator).trim() === CSRF_COOKIE) {
      return decodeURIComponent(cookie.slice(separator + 1).trim());
    }
  }
  return null;
}

/** Whether a request with this method changes state and therefore needs the CSRF header. */
export function needsCsrfToken(method: string): boolean {
  return !SAFE_METHODS.has(method.toUpperCase());
}
