// Browser preferences live in localStorage. The browser can deny access to it (disabled storage, some
// private modes): reads then fall back to "system" and writes only last for the current page, which is
// the best a per-browser preference can do without storage.

/** The stored value, or `null` when it is missing or the storage is not available. */
export function readPreference(key: string): string | null {
  try {
    return window.localStorage.getItem(key);
  } catch {
    return null;
  }
}

/** Stores `value`, or removes the key for `null`. Without storage the change only lasts for this page. */
export function writePreference(key: string, value: string | null): void {
  try {
    if (value === null) {
      window.localStorage.removeItem(key);
    } else {
      window.localStorage.setItem(key, value);
    }
  } catch {
    // Nothing else to do: the preference is already applied to the current page.
  }
}
