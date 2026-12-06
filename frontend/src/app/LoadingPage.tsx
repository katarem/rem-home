import { FullPageState } from '@/components/FullPageState';

/** Shown while the code of the first route is loaded. */
export function LoadingPage() {
  return <FullPageState status="loading" />;
}
