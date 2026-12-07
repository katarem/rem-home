import { vi } from 'vitest';

const DARK_QUERY = '(prefers-color-scheme: dark)';

/** `MediaQueryList` whose `matches` is read live, so a test can flip the system theme. */
class FakeMediaQueryList extends EventTarget implements MediaQueryList {
  onchange: MediaQueryList['onchange'] = null;
  readonly media: string;
  readonly #isMatch: () => boolean;

  constructor(media: string, isMatch: () => boolean) {
    super();
    this.media = media;
    this.#isMatch = isMatch;
  }

  get matches(): boolean {
    return this.#isMatch();
  }

  addListener(): void {
    throw new Error('Deprecated: use addEventListener');
  }

  removeListener(): void {
    throw new Error('Deprecated: use removeEventListener');
  }
}

export type ColorSchemeControl = {
  /** Switches the system theme and notifies the `change` listeners, like the OS does. */
  readonly change: (scheme: 'light' | 'dark') => void;
};

/** Stubs `window.matchMedia` (missing in jsdom) with the given system colour scheme. */
export function stubColorScheme(scheme: 'light' | 'dark'): ColorSchemeControl {
  let current = scheme;
  const darkQuery = new FakeMediaQueryList(DARK_QUERY, () => current === 'dark');
  vi.stubGlobal('matchMedia', (query: string): MediaQueryList =>
    query === DARK_QUERY ? darkQuery : new FakeMediaQueryList(query, () => false),
  );
  return {
    change: (next) => {
      current = next;
      darkQuery.dispatchEvent(new Event('change'));
    },
  };
}
