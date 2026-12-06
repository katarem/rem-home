/**
 * Builds a CSS `url()` value. The URL is written as a quoted CSS string so quotes, spaces or parentheses
 * in it cannot break out of the declaration; JSON string escaping is valid CSS string escaping for them.
 */
export function cssUrl(url: string): string {
  return `url(${JSON.stringify(url)})`;
}
