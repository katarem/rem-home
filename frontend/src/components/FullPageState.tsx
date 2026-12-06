import type { ComponentProps } from 'react';

import { PageState } from './PageState';

/** `PageState` centred on an otherwise empty page, for states shown before any layout is available. */
export function FullPageState(props: ComponentProps<typeof PageState>) {
  return (
    <main className="flex min-h-dvh items-center justify-center px-4">
      <PageState {...props} />
    </main>
  );
}
