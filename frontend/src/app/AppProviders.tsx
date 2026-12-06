import { QueryClientProvider, type QueryClient } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';

import { createQueryClient } from './queryClient';

type AppProvidersProps = {
  children: ReactNode;
  /** Tests pass their own client (no retries, isolated cache). */
  queryClient?: QueryClient;
};

export function AppProviders({ children, queryClient }: AppProvidersProps) {
  const [defaultQueryClient] = useState(createQueryClient);
  return (
    <QueryClientProvider client={queryClient ?? defaultQueryClient}>{children}</QueryClientProvider>
  );
}
